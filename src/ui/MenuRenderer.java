package ui;

import core.Difficulty;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Renderer khusus layar antarmuka (MAIN_MENU, CHAR_SELECT, PROLOGUE)
 * agar terpisah rapi dari logika gameplay di GamePanel.
 */
public class MenuRenderer {

    private static final Color BG_TOP = new Color(7, 13, 28);
    private static final Color BG_BOTTOM = new Color(16, 28, 54);
    private static final Color PANEL_DARK = new Color(13, 21, 38, 238);
    private static final Color CYAN_ACCENT = new Color(45, 212, 191);
    private static final Color AMBER_ACCENT = new Color(250, 204, 21);
    private static final Color RED_ACCENT = new Color(239, 68, 68);
    private static final Color GREEN_XBOX = new Color(34, 197, 94);
    private static final Color TEXT_LIGHT = new Color(226, 232, 240);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);

    public static final String[][] PROLOGUE_SLIDES = {
        {
            "TRANSMISI DARURAT // MARKAS PUSAT STRATOS-01",
            "Kota melayang Stratos-01 berada dalam status darurat tingkat merah. " +
            "Sindikat bersenjata Red Eclipse telah menyusup ke menara pusat dan membajak Inti Energi utama yang menopang kota di atas awan."
        },
        {
            "IDENTIFIKASI ANCAMAN // KOMANDAN VEX",
            "Operasi pengambilalihan dipimpin langsung oleh Komandan Vex bersama mech tempur SOVEREIGN di Ruang Kendali Utama (Sektor 4). " +
            "Dua unit penjaga berat, WARDEN-02 dan VALKYRIE-07, telah dikerahkan untuk memblokade jalur menuju puncak menara."
        },
        {
            "DIREKTIF OPERASI // PROTOCOL: SKYLINE",
            "Unit android tempur diaktifkan di Sektor 1. Lapor ke Komandan Vance, sinkronkan setiap Uplink Node, " +
            "tingkatkan modul tempur melalui Tech-Merchant, dan amankan Control Console sebelum Stratos-01 jatuh ke jurang langit."
        }
    };

    private static final String[] UNIT_NAMES = { "CYBER-VANGUARD", "TECHNO-ARCANIST", "NEON-PHANTOM" };
    private static final String[] UNIT_ROLES = { "MELEE BRUISER", "RANGED SPECIALIST", "HIGH-SPEED ASSASSIN" };
    private static final String[] UNIT_WEAPONS = {
        "Plasma Greatsword (24 DMG)",
        "Pulse Plasma Rifle (17 DMG)",
        "Twin Blades (18 DMG + Backstab CRIT)"
    };
    private static final String[] UNIT_SKILLS = {
        "Energy Shield (70% Reduksi, 40 ENG)",
        "Charged Beam (Tembus 64 DMG, 50 ENG)",
        "Phantom Execution (60+ DMG, Kill Reset)"
    };
    private static final String[] UNIT_ANTIAIR = {
        "W + Attack: Plasma Uppercut",
        "W + Attack/Skill: Tembak & Beam Vertikal",
        "W + Skill: Diagonal Execution (+20 ENG)"
    };
    private static final int[] UNIT_HP = { 240, 175, 195 };
    private static final int[] UNIT_STA = { 100, 100, 130 };
    private static final double[] UNIT_SPD = { 3.7, 3.9, 4.9 };
    private static final int[] UNIT_ATK = { 24, 17, 18 };
    private static final Color[] UNIT_PRIMARY = {
        new Color(37, 99, 235),
        new Color(13, 148, 136),
        new Color(147, 51, 234)
    };
    private static final Color[] UNIT_VISOR = {
        new Color(56, 189, 248),
        new Color(103, 232, 249),
        new Color(244, 114, 182)
    };

    public void renderAnimatedBackdrop(Graphics2D g2, int width, int height, double animTime) {
        GradientPaint sky = new GradientPaint(0, 0, BG_TOP, 0, height, BG_BOTTOM);
        g2.setPaint(sky);
        g2.fillRect(0, 0, width, height);

        // Parallax skyline Stratos-01 bergerak perlahan
        int farShift = (int) -((animTime * 16.0) % 240);
        g2.setColor(new Color(12, 21, 40, 210));
        for (int bx = farShift - 240; bx < width + 240; bx += 240) {
            g2.fillRect(bx + 12, 240, 88, 480);
            g2.fillRect(bx + 118, 165, 106, 555);
            g2.setColor(new Color(45, 212, 191, 32));
            for (int wy = 195; wy < 620; wy += 28) {
                g2.fillRect(bx + 132, wy, 76, 3);
            }
            g2.setColor(new Color(12, 21, 40, 210));
        }

        int midShift = (int) -((animTime * 34.0) % 320);
        g2.setColor(new Color(17, 29, 54, 225));
        for (int mx = midShift - 320; mx < width + 320; mx += 320) {
            g2.fillRect(mx + 24, 340, 104, 380);
            g2.fillRect(mx + 188, 285, 80, 435);
            g2.setColor(new Color(56, 189, 248, 70));
            g2.fillRect(mx + 24, 340, 104, 2);
            g2.fillRect(mx + 188, 285, 80, 2);
            g2.setColor(new Color(17, 29, 54, 225));
        }

        // Grid cyber halus
        g2.setColor(new Color(45, 212, 191, 14));
        int gridShift = (int) -((animTime * 24.0) % 64);
        for (int gx = gridShift; gx < width; gx += 64) {
            g2.drawLine(gx, 0, gx, height);
        }

        // Garis scanline tipis di bagian bawah
        GradientPaint mist = new GradientPaint(0, height - 160, new Color(7, 13, 28, 0),
            0, height, new Color(5, 9, 19, 235));
        g2.setPaint(mist);
        g2.fillRect(0, height - 160, width, 160);
    }

    public void renderMainMenu(Graphics2D g2, int width, int height, double animTime,
                               int selectedOption, boolean xboxConnected, String screenModeLabel) {
        renderAnimatedBackdrop(g2, width, height, animTime);

        double pulse = 0.5 + 0.5 * Math.sin(animTime * 3.0);

        g2.setColor(new Color(45, 212, 191, (int) (130 + 90 * pulse)));
        g2.fillRect(360, 112, 560, 3);

        g2.setFont(new Font("Consolas", Font.BOLD, 62));
        g2.setColor(new Color(15, 23, 42, 200));
        g2.drawString("PROTOCOL: SKYLINE", 336, 196);
        g2.setColor(TEXT_LIGHT);
        g2.drawString("PROTOCOL: SKYLINE", 332, 192);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("CYBERPUNK 2D ACTION-PLATFORMER  //  TRUE SOULSLIKE EDITION", 364, 230);

        g2.setFont(new Font("Consolas", Font.PLAIN, 13));
        g2.setColor(TEXT_MUTED);
        g2.drawString("OPERASI PENYELAMATAN INTI ENERGI KOTA MELAYANG STRATOS-01", 412, 262);

        // 4 Tombol Menu Utama (termasuk Display Mode)
        String[] labels = {
            "MULAI OPERASI",
            "PENGATURAN KONTROL",
            "MODE LAYAR: " + screenModeLabel,
            "KELUAR"
        };
        int btnX = 430;
        int btnW = 420;
        int btnH = 48;
        int startY = 340;
        int gap = 60;

        for (int i = 0; i < labels.length; i++) {
            int by = startY + i * gap;
            boolean sel = (selectedOption == i);

            g2.setColor(sel ? new Color(15, 118, 110, 225) : PANEL_DARK);
            g2.fillRect(btnX, by, btnW, btnH);
            g2.setColor(sel ? CYAN_ACCENT : new Color(71, 85, 105));
            g2.drawRect(btnX, by, btnW - 1, btnH - 1);

            if (sel) {
                g2.setColor(AMBER_ACCENT);
                g2.fillRect(btnX, by, 7, btnH);
            }

            g2.setFont(new Font("Consolas", Font.BOLD, 17));
            g2.setColor(sel ? AMBER_ACCENT : TEXT_LIGHT);
            String text = (sel ? "> " : "  ") + labels[i];
            int tw = g2.getFontMetrics().stringWidth(text);
            g2.drawString(text, btnX + (btnW - tw) / 2, by + 30);
        }

        // Bar status bawah
        g2.setColor(new Color(9, 15, 29, 215));
        g2.fillRect(0, height - 46, width, 46);
        g2.setColor(new Color(45, 212, 191, 90));
        g2.fillRect(0, height - 46, width, 1);

        g2.setFont(new Font("Consolas", Font.PLAIN, 13));
        g2.setColor(TEXT_MUTED);
        g2.drawString("[W/S / Mouse / D-Pad] Navigasi  |  [ENTER / A] Pilih  |  [F11 / ALT+ENTER] Mode Layar", 34, height - 18);

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(xboxConnected ? GREEN_XBOX : TEXT_MUTED);
        g2.drawString(xboxConnected ? "XBOX CONTROLLER: CONNECTED" : "XBOX CONTROLLER: DISCONNECTED", width - 270, height - 18);
    }

    public void renderCharSelect(Graphics2D g2, int width, int height, double animTime,
                                 int selectedUnit, Difficulty selectedDifficulty, boolean difficultyFocused) {
        renderAnimatedBackdrop(g2, width, height, animTime);

        g2.setFont(new Font("Consolas", Font.BOLD, 30));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("PERSIAPAN OPERASI  —  UNIT & DIFFICULTY", 302, 48);

        g2.setFont(new Font("Consolas", Font.PLAIN, 13));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("Pilih unit android tempur dan tingkat kecerdasan musuh sebelum diterjunkan ke Stratos-01", 282, 74);

        int cardW = 340;
        int cardH = 398;
        int gap = 36;
        int startX = 94;
        int cardY = 92;

        for (int i = 0; i < 3; i++) {
            int cx = startX + i * (cardW + gap);
            boolean sel = (selectedUnit == i);

            g2.setColor(sel ? new Color(18, 34, 58, 245) : PANEL_DARK);
            g2.fillRect(cx, cardY, cardW, cardH);

            Color border = sel ? (difficultyFocused ? new Color(100, 116, 139) : UNIT_VISOR[i]) : new Color(51, 65, 85);
            g2.setColor(border);
            g2.drawRect(cx, cardY, cardW - 1, cardH - 1);
            if (sel) {
                g2.drawRect(cx + 1, cardY + 1, cardW - 3, cardH - 3);
                g2.setColor(UNIT_VISOR[i]);
                g2.fillRect(cx, cardY, cardW, 6);
            }

            drawUnitPreviewSprite(g2, cx + cardW / 2, cardY + 76, UNIT_PRIMARY[i], UNIT_VISOR[i], animTime, sel);

            g2.setFont(new Font("Consolas", Font.BOLD, 19));
            g2.setColor(sel ? AMBER_ACCENT : TEXT_LIGHT);
            g2.drawString(UNIT_NAMES[i], cx + 24, cardY + 158);

            g2.setFont(new Font("Consolas", Font.BOLD, 12));
            g2.setColor(UNIT_VISOR[i]);
            g2.drawString("ROLE: " + UNIT_ROLES[i], cx + 24, cardY + 178);

            drawStatBar(g2, cx + 24, cardY + 196, "HP ", UNIT_HP[i] / 250.0, String.valueOf(UNIT_HP[i]), new Color(220, 38, 38));
            drawStatBar(g2, cx + 24, cardY + 219, "STA", UNIT_STA[i] / 130.0, String.valueOf(UNIT_STA[i]), new Color(234, 179, 8));
            drawStatBar(g2, cx + 24, cardY + 242, "SPD", UNIT_SPD[i] / 5.2, String.format("%.1f", UNIT_SPD[i]), new Color(56, 189, 248));
            drawStatBar(g2, cx + 24, cardY + 265, "ATK", UNIT_ATK[i] / 28.0, String.valueOf(UNIT_ATK[i]), new Color(249, 115, 22));

            g2.setColor(new Color(30, 41, 59));
            g2.fillRect(cx + 18, cardY + 294, cardW - 36, 88);
            g2.setColor(new Color(71, 85, 105));
            g2.drawRect(cx + 18, cardY + 294, cardW - 37, 87);

            g2.setFont(new Font("Consolas", Font.BOLD, 11));
            g2.setColor(TEXT_LIGHT);
            g2.drawString("ATK : " + UNIT_WEAPONS[i], cx + 26, cardY + 314);
            g2.setColor(CYAN_ACCENT);
            g2.drawString("SKL : " + UNIT_SKILLS[i], cx + 26, cardY + 338);
            g2.setColor(AMBER_ACCENT);
            g2.drawString("AIR : " + UNIT_ANTIAIR[i], cx + 26, cardY + 362);
        }

        // Panel Pemilih 6 Tingkat Kesulitan
        int diffBoxX = 94;
        int diffBoxY = 504;
        int diffBoxW = 1092;
        int diffBoxH = 92;

        g2.setColor(difficultyFocused ? new Color(18, 30, 54, 248) : PANEL_DARK);
        g2.fillRect(diffBoxX, diffBoxY, diffBoxW, diffBoxH);
        g2.setColor(difficultyFocused ? selectedDifficulty.getBadgeColor() : new Color(71, 85, 105));
        g2.drawRect(diffBoxX, diffBoxY, diffBoxW - 1, diffBoxH - 1);
        if (difficultyFocused) {
            g2.drawRect(diffBoxX + 1, diffBoxY + 1, diffBoxW - 3, diffBoxH - 3);
        }

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(difficultyFocused ? AMBER_ACCENT : CYAN_ACCENT);
        g2.drawString("TINGKAT KESULITAN  [W/S Fokus  |  Q/E atau LB/RB Ganti Cepat  |  Klik Pill]", diffBoxX + 16, diffBoxY + 19);

        Difficulty[] allDiffs = Difficulty.values();
        int pillStartX = 110;
        int pillY = 532;
        int pillW = 166;
        int pillH = 32;
        int pillStep = 179;

        for (int i = 0; i < allDiffs.length; i++) {
            Difficulty d = allDiffs[i];
            int px = pillStartX + i * pillStep;
            boolean isSel = (d == selectedDifficulty);
            Color dc = d.getBadgeColor();

            g2.setColor(isSel ? new Color(dc.getRed(), dc.getGreen(), dc.getBlue(), 60) : new Color(20, 30, 50));
            g2.fillRect(px, pillY, pillW, pillH);
            g2.setColor(isSel ? dc : new Color(64, 78, 102));
            g2.drawRect(px, pillY, pillW - 1, pillH - 1);
            if (isSel) {
                g2.fillRect(px, pillY, pillW, 3);
            }

            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            g2.setColor(isSel ? dc : TEXT_MUTED);
            String dLabel = d.getDisplayName();
            int tw = g2.getFontMetrics().stringWidth(dLabel);
            g2.drawString(dLabel, px + (pillW - tw) / 2, pillY + 21);
        }

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(selectedDifficulty.getBadgeColor());
        g2.drawString("[" + selectedDifficulty.getDisplayName() + "] ", diffBoxX + 16, diffBoxY + 83);
        int tagW = g2.getFontMetrics().stringWidth("[" + selectedDifficulty.getDisplayName() + "] ");
        g2.setFont(new Font("Consolas", Font.PLAIN, 12));
        g2.setColor(TEXT_LIGHT);
        g2.drawString(selectedDifficulty.getDescription(), diffBoxX + 16 + tagW, diffBoxY + 83);

        // Tombol Bawah: Kembali & Deploy
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(94, 612, 170, 48);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(94, 612, 170, 48);
        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("[ESC / B] Kembali", 112, 641);

        g2.setColor(new Color(15, 118, 110));
        g2.fillRect(390, 612, 500, 48);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(390, 612, 500, 48);
        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(AMBER_ACCENT);
        String deployLabel = "[ENTER / A] DEPLOY " + UNIT_NAMES[selectedUnit] + " (" + selectedDifficulty.getDisplayName() + ")";
        int dtw = g2.getFontMetrics().stringWidth(deployLabel);
        g2.drawString(deployLabel, 390 + (500 - dtw) / 2, 641);

        g2.setFont(new Font("Consolas", Font.PLAIN, 12));
        g2.setColor(TEXT_MUTED);
        g2.drawString("[A/D] Pilih  |  [W/S] Unit/Difficulty", 914, 640);
    }

    private void drawUnitPreviewSprite(Graphics2D g2, int centerX, int centerY,
                                       Color primary, Color visor, double animTime, boolean selected) {
        int bob = selected ? (int) Math.round(Math.sin(animTime * 4.5) * 3.0) : 0;
        int sw = 54;
        int sh = 84;
        int sx = centerX - sw / 2;
        int sy = centerY - sh / 2 + bob;

        if (selected) {
            g2.setColor(new Color(visor.getRed(), visor.getGreen(), visor.getBlue(), 45));
            g2.fillRect(sx - 16, sy - 10, sw + 32, sh + 20);
        }

        // Pedestal hologram bawah
        g2.setColor(new Color(visor.getRed(), visor.getGreen(), visor.getBlue(), selected ? 140 : 60));
        g2.fillRect(centerX - 42, centerY + sh / 2 + 8, 84, 5);

        Color darkArmor = new Color(15, 23, 42);
        Color steel = new Color(51, 65, 85);

        // Kaki
        g2.setColor(darkArmor);
        g2.fillRect(sx + 6, sy + 62, 15, 22);
        g2.fillRect(sx + sw - 21, sy + 62, 15, 22);

        // Torso
        g2.setColor(primary);
        g2.fillRect(sx + 3, sy + 24, sw - 6, 38);
        g2.setColor(darkArmor);
        g2.fillRect(sx + 10, sy + 30, sw - 20, 24);

        // Bahu
        g2.setColor(steel);
        g2.fillRect(sx - 2, sy + 24, 9, 16);
        g2.fillRect(sx + sw - 7, sy + 24, 9, 16);

        // Kepala & Visor
        g2.setColor(primary);
        g2.fillRect(sx + 8, sy, sw - 16, 24);
        g2.setColor(visor);
        g2.fillRect(sx + sw - 24, sy + 8, 15, 7);
    }

    private void drawStatBar(Graphics2D g2, int x, int y, String label, double ratio, String valText, Color fill) {
        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(TEXT_MUTED);
        g2.drawString(label, x, y + 10);

        int bx = x + 36;
        int bw = 205;
        int bh = 12;
        double clamped = Math.max(0.0, Math.min(1.0, ratio));

        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(bx, y, bw, bh);
        g2.setColor(fill);
        g2.fillRect(bx, y, (int) Math.round(bw * clamped), bh);
        g2.setColor(new Color(71, 85, 105));
        g2.drawRect(bx, y, bw - 1, bh - 1);

        g2.setColor(TEXT_LIGHT);
        g2.drawString(valText, bx + bw + 10, y + 10);
    }

    public void renderPrologue(Graphics2D g2, int width, int height, double animTime,
                               int slideIndex, int visibleChars, int selectedUnit) {
        renderAnimatedBackdrop(g2, width, height, animTime);

        // Overlay gelap dramatis
        g2.setColor(new Color(5, 10, 22, 185));
        g2.fillRect(0, 0, width, height);

        int px = 140;
        int py = 140;
        int pw = 1000;
        int ph = 420;

        g2.setColor(PANEL_DARK);
        g2.fillRect(px, py, pw, ph);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(px, py, pw, ph);
        g2.fillRect(px, py, 8, ph);

        int safeSlide = Math.max(0, Math.min(PROLOGUE_SLIDES.length - 1, slideIndex));
        String header = PROLOGUE_SLIDES[safeSlide][0];
        String fullBody = PROLOGUE_SLIDES[safeSlide][1];
        String shownBody = fullBody.substring(0, Math.min(fullBody.length(), Math.max(0, visibleChars)));

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(RED_ACCENT);
        g2.drawString("BRIEFING OPERASI [" + (safeSlide + 1) + "/" + PROLOGUE_SLIDES.length + "]   |   UNIT: "
            + UNIT_NAMES[selectedUnit], px + 36, py + 42);

        g2.setFont(new Font("Consolas", Font.BOLD, 24));
        g2.setColor(AMBER_ACCENT);
        g2.drawString(header, px + 36, py + 86);

        g2.setColor(new Color(45, 212, 191, 90));
        g2.fillRect(px + 36, py + 104, pw - 72, 2);

        g2.setFont(new Font("Consolas", Font.PLAIN, 19));
        g2.setColor(TEXT_LIGHT);
        List<String> lines = wrapText(shownBody, 76);
        int ly = py + 154;
        for (String line : lines) {
            g2.drawString(line, px + 36, ly);
            ly += 34;
        }

        // Kursor ketik berkedip saat masih mengetik
        if (visibleChars < fullBody.length() && ((int) (animTime * 6) % 2 == 0)) {
            String lastLine = lines.isEmpty() ? "" : lines.get(lines.size() - 1);
            int curX = px + 36 + lastLine.length() * 11;
            int curY = ly - 34;
            g2.setColor(CYAN_ACCENT);
            g2.fillRect(curX, curY - 16, 10, 20);
        }

        // Indikator dot halaman
        for (int i = 0; i < PROLOGUE_SLIDES.length; i++) {
            g2.setColor(i == safeSlide ? CYAN_ACCENT : new Color(71, 85, 105));
            g2.fillRect(px + 36 + i * 28, py + ph - 36, 18, 6);
        }

        // Prompt lanjut
        boolean finishedTyping = visibleChars >= fullBody.length();
        String nextLabel = !finishedTyping
            ? "[ENTER / SPACE / A / Klik] Tampilkan Penuh"
            : (safeSlide < PROLOGUE_SLIDES.length - 1
                ? "[ENTER / SPACE / A / Klik] Lanjut Briefing ->"
                : "[ENTER / SPACE / A / Klik] TERJUN KE SEKTOR 1 ->");
        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(CYAN_ACCENT);
        g2.drawString(nextLabel, px + pw - 420, py + ph - 26);

        // Tombol Skip di kanan bawah
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(960, 610, 180, 42);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(960, 610, 180, 42);
        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(TEXT_MUTED);
        g2.drawString("[ESC / B] Skip Intro", 980, 636);
    }

    private List<String> wrapText(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        if (text.isEmpty()) {
            return lines;
        }
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            if (current.length() + w.length() + 1 > maxChars) {
                lines.add(current.toString());
                current = new StringBuilder(w);
            } else {
                if (current.length() > 0) current.append(' ');
                current.append(w);
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }
}