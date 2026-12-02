# ARCHITECTURE.md — PROTOCOL: SKYLINE (Context Anchor)

> **Instruksi untuk AI Coding Assistant:**
> File ini adalah *Single Source of Truth* untuk proyek **PROTOCOL: SKYLINE**. Ikuti persis struktur *package*, nama kelas, *method signature*, dan angka *balancing* di bawah ini. Jangan menambahkan fitur di luar *step* yang diminta dan jangan menggunakan pustaka eksternal di luar Java SE standar.

---

## 1. Identitas & Standar Teknis
- **Judul:** PROTOCOL: SKYLINE
- **Genre & Tema:** 2D Side-Scroller Action-Platformer (*True Soulslike*) — Sci-Fi Militer / Cyberpunk (Kota Melayang Stratos-01)
- **Teknologi:** Java SE Murni — Java Swing / AWT (`Graphics2D`), `javax.sound.sampled` (`.wav`). **Tanpa library eksternal.**
- **Resolusi Viewport:** `1280 x 720` | **Target FPS:** `60 FPS` (Fixed/Stabilized loop)
- **Rendering Rule:** Wajib menggunakan `RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR` dan mematikan antialiasing gambar untuk *sprite/pixel art*.
- **Input Rule:** Gunakan `boolean[]` pada `InputHandler` untuk tombol tahan (`A`, `D`, `Space`, `J`, `K`, `Shift`/`L`) dan *edge-trigger* (hanya aktif 1 frame saat ditekan) untuk `E`, `Q`/`H`, `Esc`.
- **UI Rule:** Seluruh rendering menu, HUD, *overlay*, dan *banner* dipisahkan ke `ui/UIManager.java` agar `GamePanel.java` tetap ringkas.

---

## 2. Struktur Direktori & Package (`src/`)

```text
src/
├── main/
│   ├── Main.java                 # Entry point JFrame (1280x720)
│   ├── GamePanel.java            # 60 FPS Game Loop, update(), render(), State delegator
│   └── GameState.java            # Enum state permainan
├── core/
│   ├── InputHandler.java         # KeyListener: held keys + edge-triggered keys
│   ├── Camera.java               # Smooth X-tracking + map clamping (0 .. mapWidth - 1280)
│   ├── SoundManager.java         # javax.sound.sampled (.wav BGM & SFX)
│   └── WorldManager.java         # 4 GameMap, backtracking, active Checkpoint, 1 DroppedPoint, permanent flags
├── ui/
│   └── UIManager.java            # Main Menu, Char Select, Prologue, HUD, Boss Bar, Dialog/Shop/Pause Overlay, Banners, Victory
├── entity/
│   ├── Entity.java               # [Abstract] x, y, width, height, vx, vy, AABB, update(double dt), render(Graphics2D g, Camera cam)
│   ├── Damageable.java           # [Interface] takeDamage(int amount, double knockbackX), isAlive()
│   ├── Interactable.java         # [Interface] interact(PlayableCharacter player, WorldManager world), getPromptText(), getBounds()
│   ├── Hazard.java               # [Interface] getHazardDamage(), isActive(), getBounds()
│   ├── player/
│   │   ├── PlayableCharacter.java # [Abstract extends Entity implements Damageable]
│   │   ├── CyberVanguard.java     # Melee
│   │   ├── TechnoArcanist.java    # Ranged
│   │   └── NeonPhantom.java       # Assassin
│   ├── enemy/
│   │   ├── Enemy.java             # [Abstract extends Entity implements Damageable] AI State Machine
│   │   ├── PatrolAndroid.java     # Ground patrol + melee
│   │   ├── Turret.java            # Static + laser telegraph + projectile
│   │   ├── Drone.java             # Flying (no gravity) + diagonal plasma
│   │   ├── WardenMiniBoss.java    # Map 2 Mini-Boss (1 Phase, no respawn)
│   │   ├── ValkyrieMiniBoss.java  # Map 3 Mini-Boss (1 Phase, no respawn, opens EnergyBarrier)
│   │   └── SovereignBoss.java     # Map 4 Final Boss (2 Phases, Overdrive < 50% HP)
│   ├── npc/
│   │   ├── NPC.java               # [Abstract extends Entity implements Interactable]
│   │   ├── MissionCommander.java  # Map 1: opens initial gate
│   │   └── TechMerchant.java      # Map 2 & 3: opens Shop overlay
│   └── combat/
│       └── Projectile.java        # Player/Enemy bullets, ChargedBeam (piercing), FloorShockwave, SweepingLaser
└── world/
    ├── GameMap.java               # List<Platform>, List<Enemy>, List<Interactable>, List<Hazard>, portals
    ├── Platform.java              # Solid AABB platform (+ subclass MovingPlatform)
    ├── LaserTrap.java             # [implements Hazard] Timed on/off laser
    ├── Checkpoint.java            # [implements Interactable] Uplink Node
    ├── DroppedPoint.java          # [implements Interactable] Global single black box (mapId, x, y, amount)
    ├── ShortcutGate.java          # [implements Interactable] One-way permanent shortcut (Map 3)
    ├── EnergyBarrier.java         # Solid gate Map 3 -> Map 4 (permanent off after VALKYRIE-07)
    ├── FogGate.java               # [implements Interactable] Boss arena entrance Map 4 (locks from inside)
    └── ControlConsole.java        # [implements Interactable] Victory trigger after Boss defeated
```

---

## 3. Kontrak Inti & Enum

### `main.GameState`
```java
public enum GameState {
    MAIN_MENU, CHAR_SELECT, PROLOGUE, PLAYING, DIALOG, SHOP, PAUSED, VICTORY
}
```

### `entity.enemy.Enemy.AIState`
```java
public enum AIState {
    IDLE, CHASE, TELEGRAPH, ATTACK, RECOVERY
}
```

### Kontrak Interface
- **`Damageable`:**
  - `void takeDamage(int amount, double knockbackX);`
  - `boolean isAlive();`
- **`Interactable`:**
  - `void interact(PlayableCharacter player, WorldManager world);`
  - `String getPromptText();`
  - `Rectangle2D.Double getBounds();`
- **`Hazard`:**
  - `int getHazardDamage();`
  - `boolean isActive();`
  - `Rectangle2D.Double getBounds();`

---

## 4. Parameter Balancing & Aturan True Soulslike

### Kontrol Pemain
- `A` / `D`: Gerak kiri/kanan (dikunci saat *animation commitment* serang / *dodge*)
- `Space`: Lompat (hanya saat `grounded == true`)
- `J`: Basic Attack (isi Energi saat kena musuh; ada *animation lock* singkat)
- `K`: Active Skill (polimorfik per karakter)
- `Shift` / `L`: **Dodge Roll** universal (`30` Stamina, `0.25s` *i-frames*)
- `Q` / `H`: **Repair Kit** (pulihkan `50%` Max HP; *heal lock* / perlambatan gerak `0.8s`)
- `E`: Interaksi (`Interactable` terdekat dalam jangkauan)
- `Esc`: Pause Menu

### Statistik 3 Karakter (`PlayableCharacter`)
| Karakter | Role | Max HP | Stamina | Speed | Basic (`J`) | Active Skill (`K`) |
| :--- | :--- | :---: | :---: | :---: | :--- | :--- |
| **Cyber-Vanguard** | Melee | 140 | 100 | 3.6 | 24 dmg + knockback (+15 Energi) | **Energy Shield**: -80% dmg 2.5s (40 Energi) |
| **Techno-Arcanist** | Ranged | 95 | 100 | 3.8 | 17 dmg proyektil (+12 Energi) | **Charged Beam**: 58 dmg tembus musuh (50 Energi) |
| **Neon-Phantom** | Assassin | 115 | 120 | 4.8 | 15 dmg cepat (+12 Energi) | **Phase Dash**: tembus musuh + kebal + 35 dmg (35 Energi) |

- **Regen Stamina:** `28/detik` setelah jeda `0.6s` tidak memakai Stamina.
- **Energi:** Max `100`, tidak regen pasif; hanya bertambah saat Basic Attack mengenai musuh atau penuh di Checkpoint.
- **I-Frames pasca kena hit:** `1.0s` (+ efek *blinking*) & *knockback* ringan.

### Ekonomi Skill Point & Upgrade (`TechMerchant`)
- **Max HP (+20/Lv, max Lv 5):** `50, 100, 175, 275, 400` SP
- **Attack Damage (+5/Lv, max Lv 5):** `50, 100, 175, 275, 400` SP
- **Repair Kit Slot (+1, awal 3, max 5):** `150` SP (slot 4), `300` SP (slot 5)

### Musuh & Boss
| Entitas | HP | Drop SP | Catatan Khusus |
| :--- | :---: | :---: | :--- |
| **Patrol Android** | 60 | 25 | Darat, *melee* 18 dmg (telegraph 0.45s) |
| **Turret / Sniper** | 50 | 30 | Statis, proyektil 20 dmg (telegraph laser merah 0.6s) |
| **Drone** | 45 | 35 | Udara (no gravity), plasma diagonal 15 dmg (telegraph 0.5s) |
| **WARDEN-02** (Map 2) | 300 | 150 | Mini-Boss 1 Fase, tidak *respawn* (Shield Charge 30, Ground Slam 35) |
| **VALKYRIE-07** (Map 3) | 380 | 220 | Mini-Boss 1 Fase, tidak *respawn*, buka `EnergyBarrier` permanen (Laser Barrage 22, Dive Strike 35) |
| **Komandan Vex / SOVEREIGN** (Map 4) | 650 | 0 | Final Boss 2 Fase. Fase 1: Dash Slash (32), Plasma Volley (24). Fase 2 (`< 50%` HP, Overdrive): aura merah, jeda `-30%`, + Floor Shockwave (40) & Sweeping Laser (38). |

### Aturan Kritis Anti-Bug (Edge Cases)
1. **AABB Collision:** Wajib pisahkan resolusi sumbu X dulu, lalu sumbu Y.
2. **Single Corpse Run:** Hanya ada **1 `DroppedPoint` aktif global** di `WorldManager`. Mati ke-2 sebelum mengambilnya = yang lama **hangus permanen**.
3. **Jatuh ke Jurang:** `DroppedPoint` diletakkan di `(lastSafeX, lastSafeY)`, bukan di dasar jurang.
4. **Permanensi Dunia:** Flag `isMap1GateOpen`, `isWardenDefeated`, `isValkyrieDefeated`, `isShortcutOpen`, `isBossDoorUnlocked`, dan `isFinalBossDefeated` **TIDAK di-reset** saat pemain mati.
5. **Reset Ruang Boss:** Jika mati di Map 4, HP `SovereignBoss` reset ke 100% (Fase 1), `FogGate` kembali tertutup, dan `DroppedPoint` tetap berada di dalam Map 4.

---

## 5. Checklist 11 Micro-Sprint
- [x] **Step 0:** Setup folder, `ARCHITECTURE.md`, `git init`
- [ ] **Step 1:** `Main`, `GameState`, `InputHandler`, kerangka `GamePanel` (60 FPS)
- [ ] **Step 2:** `Entity`, `Damageable`, `Interactable`, `Hazard`, `Platform`, `MovingPlatform`, `Camera`
- [ ] **Step 3:** `PlayableCharacter`, `CyberVanguard`, fisika AABB & `Dodge Roll`
- [ ] **Step 4:** `GameMap`, `LaserTrap`, `WorldManager` (4 Map Greybox & Backtracking)
- [ ] **Step 5:** `Projectile`, `TechnoArcanist`, `NeonPhantom`, lengkapi skill `CyberVanguard`
- [ ] **Step 6:** `Enemy`, `PatrolAndroid`, `Turret`, `Drone` (AI 3 Fase)
- [ ] **Step 7:** `Checkpoint`, `DroppedPoint`, `NPC`, `MissionCommander`, `TechMerchant`
- [ ] **Step 8:** `ShortcutGate`, `EnergyBarrier`, `FogGate`, `WardenMiniBoss`, `ValkyrieMiniBoss`
- [ ] **Step 9:** `SovereignBoss` (2 Fase) & `ControlConsole` (Victory)
- [ ] **Step 10:** `UIManager` (Menu, Char Select, Prolog, HUD, Overlay, Banner, Victory)
- [ ] **Step 11:** `SoundManager` (`.wav`), visual polish (Nearest-Neighbor), QA 5 Edge Cases