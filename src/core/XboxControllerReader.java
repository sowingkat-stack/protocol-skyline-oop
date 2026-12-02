package core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Set;

/**
 * Pembaca Xbox Controller (XInput Windows) murni Java SE tanpa JAR eksternal.
 * Menggunakan Java Foreign Function & Memory API (JDK 22+) secara langsung,
 * dengan fallback otomatis ke PowerShell XInput bridge untuk JDK 17/21.
 */
public class XboxControllerReader {

    public enum XboxInput {
        NONE("---"),
        A("A"),
        B("B"),
        X("X"),
        Y("Y"),
        LB("LB"),
        RB("RB"),
        LT("LT"),
        RT("RT"),
        BACK("BACK"),
        START("START"),
        LS_CLICK("LS CLICK"),
        RS_CLICK("RS CLICK"),
        DPAD_UP("D-PAD UP"),
        DPAD_DOWN("D-PAD DOWN"),
        DPAD_LEFT("D-PAD LEFT"),
        DPAD_RIGHT("D-PAD RIGHT"),
        LS_UP("LS UP"),
        LS_DOWN("LS DOWN"),
        LS_LEFT("LS LEFT"),
        LS_RIGHT("LS RIGHT");

        private final String label;

        XboxInput(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private static final int STICK_DEADZONE = 9500;
    private static final int TRIGGER_THRESHOLD = 65;

    private volatile boolean connected = false;
    private volatile int rawButtons = 0;
    private volatile int leftTrigger = 0;
    private volatile int rightTrigger = 0;
    private volatile int thumbLX = 0;
    private volatile int thumbLY = 0;

    private final Set<XboxInput> currentDown = EnumSet.noneOf(XboxInput.class);
    private final Set<XboxInput> previousDown = EnumSet.noneOf(XboxInput.class);
    private final Set<XboxInput> justPressed = EnumSet.noneOf(XboxInput.class);

    // Java 22+ FFM Reflection Handles
    private boolean ffmReady = false;
    private Method mhInvokeExact = null;
    private Object xinputGetStateHandle = null;
    private Object stateSegment = null;
    private Object byteLayout = null;
    private Object shortLayout = null;
    private Method segGetByte = null;
    private Method segGetShort = null;

    // Fallback PowerShell helper untuk JDK < 22
    private Thread fallbackThread = null;
    private volatile boolean running = true;

    public XboxControllerReader() {
        if (!initFfmXInput()) {
            startPowerShellBridge();
        }
    }

    private boolean initFfmXInput() {
        try {
            Class<?> arenaClass = Class.forName("java.lang.foreign.Arena");
            Class<?> linkerClass = Class.forName("java.lang.foreign.Linker");
            Class<?> lookupClass = Class.forName("java.lang.foreign.SymbolLookup");
            Class<?> funcDescClass = Class.forName("java.lang.foreign.FunctionDescriptor");
            Class<?> memLayoutClass = Class.forName("java.lang.foreign.MemoryLayout");
            Class<?> valueLayoutClass = Class.forName("java.lang.foreign.ValueLayout");
            Class<?> memSegClass = Class.forName("java.lang.foreign.MemorySegment");
            Class<?> methodHandleClass = Class.forName("java.lang.invoke.MethodHandle");

            Object globalArena = arenaClass.getMethod("global").invoke(null);
            Object linker = linkerClass.getMethod("nativeLinker").invoke(null);

            Object lookup = null;
            for (String dll : new String[] { "xinput1_4", "xinput9_1_0", "xinput1_3" }) {
                try {
                    lookup = lookupClass.getMethod("libraryLookup", String.class, arenaClass)
                        .invoke(null, dll, globalArena);
                    if (lookup != null) break;
                } catch (Exception ignored) {
                }
            }
            if (lookup == null) {
                return false;
            }

            Object optSymbol = lookupClass.getMethod("find", String.class).invoke(lookup, "XInputGetState");
            boolean present = (Boolean) optSymbol.getClass().getMethod("isPresent").invoke(optSymbol);
            if (!present) {
                return false;
            }
            Object symbol = optSymbol.getClass().getMethod("get").invoke(optSymbol);

            Object javaInt = valueLayoutClass.getField("JAVA_INT").get(null);
            Object addressLayout = valueLayoutClass.getField("ADDRESS").get(null);
            byteLayout = valueLayoutClass.getField("JAVA_BYTE").get(null);
            shortLayout = valueLayoutClass.getField("JAVA_SHORT").get(null);

            Object layoutArray = java.lang.reflect.Array.newInstance(memLayoutClass, 2);
            java.lang.reflect.Array.set(layoutArray, 0, javaInt);
            java.lang.reflect.Array.set(layoutArray, 1, addressLayout);

            Object desc = funcDescClass.getMethod("of", memLayoutClass, layoutArray.getClass())
                .invoke(null, javaInt, layoutArray);

            Class<?> linkerOptionArrayClass = Class.forName("[Ljava.lang.foreign.Linker$Option;");
            Object emptyOptions = java.lang.reflect.Array.newInstance(
                Class.forName("java.lang.foreign.Linker$Option"), 0);

            xinputGetStateHandle = linkerClass.getMethod("downcallHandle", memSegClass, funcDescClass, linkerOptionArrayClass)
                .invoke(linker, symbol, desc, emptyOptions);

            stateSegment = arenaClass.getMethod("allocate", long.class, long.class)
                .invoke(globalArena, 16L, 4L);

            mhInvokeExact = methodHandleClass.getMethod("invokeWithArguments", Object[].class);
            Class<?> ofByteClass = Class.forName("java.lang.foreign.ValueLayout$OfByte");
            Class<?> ofShortClass = Class.forName("java.lang.foreign.ValueLayout$OfShort");
            segGetByte = memSegClass.getMethod("get", ofByteClass, long.class);
            segGetShort = memSegClass.getMethod("get", ofShortClass, long.class);

            ffmReady = true;
            return true;
        } catch (Throwable t) {
            ffmReady = false;
            return false;
        }
    }

    private void pollFfmOnce() {
        try {
            Object[] args = new Object[] { 0, stateSegment };
            int result = (Integer) mhInvokeExact.invoke(xinputGetStateHandle, (Object) args);
            if (result == 0) {
                connected = true;
                short wButtons = (Short) segGetShort.invoke(stateSegment, shortLayout, 4L);
                byte bLT = (Byte) segGetByte.invoke(stateSegment, byteLayout, 6L);
                byte bRT = (Byte) segGetByte.invoke(stateSegment, byteLayout, 7L);
                short sLX = (Short) segGetShort.invoke(stateSegment, shortLayout, 8L);
                short sLY = (Short) segGetShort.invoke(stateSegment, shortLayout, 10L);

                rawButtons = wButtons & 0xFFFF;
                leftTrigger = bLT & 0xFF;
                rightTrigger = bRT & 0xFF;
                thumbLX = sLX;
                thumbLY = sLY;
            } else {
                connected = false;
                rawButtons = 0;
                leftTrigger = 0;
                rightTrigger = 0;
                thumbLX = 0;
                thumbLY = 0;
            }
        } catch (Throwable t) {
            connected = false;
        }
    }

    private void startPowerShellBridge() {
        fallbackThread = new Thread(() -> {
            String psScript =
                "$code = @'\n" +
                "using System;\n" +
                "using System.Runtime.InteropServices;\n" +
                "public class XInputBridge {\n" +
                "  [StructLayout(LayoutKind.Sequential)] public struct Gamepad { public ushort b; public byte lt, rt; public short lx, ly, rx, ry; }\n" +
                "  [StructLayout(LayoutKind.Sequential)] public struct State { public uint p; public Gamepad g; }\n" +
                "  [DllImport(\"xinput1_4.dll\")] public static extern uint XInputGetState(uint i, ref State s);\n" +
                "  public static string Poll() {\n" +
                "    State s = new State();\n" +
                "    if (XInputGetState(0, ref s) != 0) return \"0\";\n" +
                "    return \"1,\" + s.g.b + \",\" + s.g.lt + \",\" + s.g.rt + \",\" + s.g.lx + \",\" + s.g.ly;\n" +
                "  }\n" +
                "}\n" +
                "'@\n" +
                "Add-Type -TypeDefinition $code -ErrorAction SilentlyContinue\n" +
                "while ($true) { [Console]::Out.WriteLine([XInputBridge]::Poll()); Start-Sleep -Milliseconds 16 }\n";

            try {
                ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-NonInteractive", "-Command", psScript
                );
                pb.redirectErrorStream(true);
                Process proc = pb.start();
                Runtime.getRuntime().addShutdownHook(new Thread(proc::destroyForcibly));

                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (running && (line = br.readLine()) != null) {
                        if (line.startsWith("1,")) {
                            String[] parts = line.split(",");
                            if (parts.length >= 6) {
                                connected = true;
                                rawButtons = Integer.parseInt(parts[1]);
                                leftTrigger = Integer.parseInt(parts[2]);
                                rightTrigger = Integer.parseInt(parts[3]);
                                thumbLX = Integer.parseInt(parts[4]);
                                thumbLY = Integer.parseInt(parts[5]);
                            }
                        } else if ("0".equals(line.trim())) {
                            connected = false;
                            rawButtons = 0;
                            leftTrigger = 0;
                            rightTrigger = 0;
                            thumbLX = 0;
                            thumbLY = 0;
                        }
                    }
                }
            } catch (Exception ignored) {
                connected = false;
            }
        }, "XboxXInput-Bridge");
        fallbackThread.setDaemon(true);
        fallbackThread.start();
    }

    public void update() {
        if (ffmReady) {
            pollFfmOnce();
        }

        previousDown.clear();
        previousDown.addAll(currentDown);
        currentDown.clear();
        justPressed.clear();

        if (!connected) {
            return;
        }

        int b = rawButtons;
        if ((b & 0x0001) != 0) currentDown.add(XboxInput.DPAD_UP);
        if ((b & 0x0002) != 0) currentDown.add(XboxInput.DPAD_DOWN);
        if ((b & 0x0004) != 0) currentDown.add(XboxInput.DPAD_LEFT);
        if ((b & 0x0008) != 0) currentDown.add(XboxInput.DPAD_RIGHT);
        if ((b & 0x0010) != 0) currentDown.add(XboxInput.START);
        if ((b & 0x0020) != 0) currentDown.add(XboxInput.BACK);
        if ((b & 0x0040) != 0) currentDown.add(XboxInput.LS_CLICK);
        if ((b & 0x0080) != 0) currentDown.add(XboxInput.RS_CLICK);
        if ((b & 0x0100) != 0) currentDown.add(XboxInput.LB);
        if ((b & 0x0200) != 0) currentDown.add(XboxInput.RB);
        if ((b & 0x1000) != 0) currentDown.add(XboxInput.A);
        if ((b & 0x2000) != 0) currentDown.add(XboxInput.B);
        if ((b & 0x4000) != 0) currentDown.add(XboxInput.X);
        if ((b & 0x8000) != 0) currentDown.add(XboxInput.Y);

        if (leftTrigger >= TRIGGER_THRESHOLD) currentDown.add(XboxInput.LT);
        if (rightTrigger >= TRIGGER_THRESHOLD) currentDown.add(XboxInput.RT);

        if (thumbLX <= -STICK_DEADZONE) currentDown.add(XboxInput.LS_LEFT);
        if (thumbLX >= STICK_DEADZONE) currentDown.add(XboxInput.LS_RIGHT);
        if (thumbLY >= STICK_DEADZONE) currentDown.add(XboxInput.LS_UP);
        if (thumbLY <= -STICK_DEADZONE) currentDown.add(XboxInput.LS_DOWN);

        for (XboxInput input : currentDown) {
            if (!previousDown.contains(input)) {
                justPressed.add(input);
            }
        }
    }

    public boolean isDown(XboxInput input) {
        return input != null && input != XboxInput.NONE && currentDown.contains(input);
    }

    public boolean isJustPressed(XboxInput input) {
        return input != null && input != XboxInput.NONE && justPressed.contains(input);
    }

    public XboxInput consumeAnyJustPressed() {
        for (XboxInput input : justPressed) {
            if (input != XboxInput.NONE) {
                return input;
            }
        }
        return null;
    }

    public boolean isConnected() {
        return connected;
    }

    public void shutdown() {
        running = false;
    }
}