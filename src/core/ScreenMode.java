package core;

public enum ScreenMode {
    WINDOWED("WINDOWED"),
    BORDERLESS("BORDERLESS WINDOW"),
    FULLSCREEN("FULLSCREEN");

    private final String displayName;

    ScreenMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ScreenMode next() {
        ScreenMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}