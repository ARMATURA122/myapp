package com.pvpvisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class PvpConfig {
    public static final String[] HIT_STYLES = {"Крит", "Кровь", "Искры", "Огонь", "Магия", "Метка жертвы", "Звёзды", "Сердца", "Снежинки", "Свечение", "Светлячки"};
    public static final String[] AURA_STYLES = {"Пыль", "Огонь", "Души", "Дым"};
    public static final String[] COLORS = {"Красный", "Оранжевый", "Фиолетовый", "Голубой", "Зелёный", "Розовый"};
    public static final int[] COLOR_RGB = {0xE01818, 0xFF8A1E, 0xA23BFF, 0x22D3EE, 0x34D058, 0xFF5FA8};
    public static final String[] AURA_MODES = {"Всегда", "Мало HP", "Комбо 3+"};
    public static final String[] SKY_NAMES = {"Обычное", "Эклипс", "Багровая ночь", "Неон-закат", "Звёздная", "Аврора", "Белое", "Кровавая луна", "Космос", "Розовое"};
    public static final String[] BRAND_WHO = {"Только я", "Все игроки"};
    public static final String[] THEME_NAMES = {"Красный", "Малиновый", "Оранжевый", "Фиолетовый", "Голубой", "Зелёный", "Розовый", "Белый"};
    public static final int[] THEME_RGB = {0xE01818, 0xC8103C, 0xFF7A1E, 0xA23BFF, 0x22D3EE, 0x34D058, 0xFF5FA8, 0xF0F0F0};

    // HUD
    public boolean targetHud = true;
    public boolean armorHud = true;
    public boolean statsHud = true;
    public boolean infoHud = true;
    public boolean damageNumbers = true;
    public boolean armorShowHands = true;
    public int hudScale = 100;
    public int targetX = 50, targetY = 62;
    public int armorX = 1, armorY = 30;
    public int statsX = 1, statsY = 1;
    public int infoX = 1, infoY = 78;

    // Эффекты ударов
    public boolean hitParticles = true;
    public int hitStyle = 5;
    public int hitCount = 12;
    public int hitSize = 100;
    public boolean hitBubble = true;
    public boolean killEffect = true;
    public boolean killSword = true;
    public boolean hurtFlash = true;
    public boolean lowHpVignette = true;
    public int lowHpThreshold = 8;

    // Берсерк
    public boolean brandBack = true;
    public int brandWho = 0;
    public int brandPulse = 5;
    public boolean sheath = true;
    public boolean sheathStraps = true;

    // Модели оружия: какой из 6 мечей показывать на каждом ванильном мече, скины винтовок
    public int[] swordModel = {0, 1, 2, 3, 4, 5};
    public int awpSkin = 0;
    public int akSkin = 0;

    // Интерфейс
    public boolean uiMono = true;
    public boolean uiFont = true;
    public boolean uiGif = false;
    public int uiDim = 15;
    public int viewPreset = 0;
    public int gunFlip = 0;
    public int wings = 0;
    public boolean gunArm = true;
    public boolean reloadAnim = true;
    public boolean reloadSound = true;

    // Мир
    public boolean fullbright = false;
    public boolean zoomOn = true;
    public int zoomFov = 30;
    public boolean fixTime = false;
    public int timeHour = 0;
    public int skyPreset = 0;
    public boolean hudModel = true;
    public boolean buffHud = true;
    public boolean keyHud = true;
    public boolean cardMenu = true;
    public boolean rustUi = true;
    public boolean rustBars = true;
    public boolean miniMap = true;
    public boolean maskView = true;
    public boolean homeSet = false;
    public int homeX = 0, homeZ = 0;
    public boolean rustPause = true;
    public boolean liveClouds = true;
    public int hat = 0;
    public int themeHue = 0;
    public int killStyle = 3;
    public int axeModel = 0;
    public boolean customTitle = true;
    public boolean spirits = true;
    public int ambience = 0;
    public int layoutVersion = 0;
    public int cape = 0;
    public int pet = 0;
    public int hitColor = 0;
    public int[] totemPixels = new int[256];
    public boolean lowFire = true;
    public boolean lowShield = true;
    public boolean hitMarker = true;
    public boolean killSound = true;
    public boolean targetBox = true;
    public boolean wingParticles = true;

    // Положение рук
    public boolean viewModel = false;
    public int vmX = 0, vmY = 0, vmZ = 0, vmScale = 100, vmRot = 0, gunPitch = 0;

    // Панели меню
    public int[] panelX = {-1, -1, -1, -1, -1, -1, -1};
    public int[] panelY = {-1, -1, -1, -1, -1, -1, -1};
    public boolean[] panelCollapsed = new boolean[7];
    public int brandSize = 100;
    public boolean aura = false;
    public int auraStyle = 0;
    public int auraColor = 0;
    public int auraMode = 1;
    public int auraDensity = 2;

    // Мечи и тема
    public boolean targetRing = true;
    public boolean jumpCircle = true;
    public int ringSpeed = 5;
    public boolean equipAnim = true;
    public int equipSpeed = 100;
    public boolean equipFx = true;
    public int themeRGB = 0xE01818;
    public boolean tintGif = true;

    // Статистика
    public boolean showCps = true;
    public boolean showCombo = true;
    public boolean showReach = true;
    public boolean showFps = false;
    public boolean showPing = false;

    // Окно настроек
    public int windowX = -1, windowY = -1;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static PvpConfig INSTANCE = new PvpConfig();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("pvpvisuals.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f)) {
                    PvpConfig c = GSON.fromJson(r, PvpConfig.class);
                    if (c != null) INSTANCE = c;
                }
            }
        } catch (Exception ignored) {
        }
        INSTANCE.clamp();
        save();
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(file())) {
            GSON.toJson(INSTANCE, w);
        } catch (Exception ignored) {
        }
    }

    // ---- позиции блоков HUD (в процентах) ----
    public boolean enabled(Hud.Block b) {
        switch (b) {
            case TARGET: return targetHud;
            case ARMOR: return armorHud;
            case STATS: return statsHud;
            default: return infoHud;
        }
    }

    public int px(Hud.Block b) {
        switch (b) {
            case TARGET: return targetX;
            case ARMOR: return armorX;
            case STATS: return statsX;
            default: return infoX;
        }
    }

    public int py(Hud.Block b) {
        switch (b) {
            case TARGET: return targetY;
            case ARMOR: return armorY;
            case STATS: return statsY;
            default: return infoY;
        }
    }

    public void setPos(Hud.Block b, int x, int y) {
        x = cl(x, 0, 100);
        y = cl(y, 0, 100);
        switch (b) {
            case TARGET: targetX = x; targetY = y; break;
            case ARMOR: armorX = x; armorY = y; break;
            case STATS: statsX = x; statsY = y; break;
            default: infoX = x; infoY = y; break;
        }
    }

    public void resetPositions() {
        PvpConfig d = new PvpConfig();
        targetX = d.targetX; targetY = d.targetY;
        armorX = d.armorX; armorY = d.armorY;
        statsX = d.statsX; statsY = d.statsY;
        infoX = d.infoX; infoY = d.infoY;
    }

    private static int cl(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public void clamp() {
        hudScale = cl(hudScale, 50, 200);
        targetX = cl(targetX, 0, 100); targetY = cl(targetY, 0, 100);
        armorX = cl(armorX, 0, 100); armorY = cl(armorY, 0, 100);
        statsX = cl(statsX, 0, 100); statsY = cl(statsY, 0, 100);
        infoX = cl(infoX, 0, 100); infoY = cl(infoY, 0, 100);
        hitStyle = cl(hitStyle, 0, HIT_STYLES.length - 1);
        hitCount = cl(hitCount, 1, 40);
        hitSize = cl(hitSize, 50, 200);
        lowHpThreshold = cl(lowHpThreshold, 1, 20);
        brandWho = cl(brandWho, 0, BRAND_WHO.length - 1);
        brandPulse = cl(brandPulse, 1, 10);
        brandSize = cl(brandSize, 50, 150);
        uiDim = cl(uiDim, 0, 80);
        gunFlip = cl(gunFlip, 0, 3);
        wings = cl(wings, 0, 4);
        awpSkin = cl(awpSkin, 0, 8);
        akSkin = cl(akSkin, 0, 8);
        if (layoutVersion < 1) {
            layoutVersion = 1;
            statsX = 1;
            statsY = 1;
        }
        if (layoutVersion < 2) {
            layoutVersion = 2;
            gunPitch = 0;
            gunFlip = 0;
        }
        if (layoutVersion < 3) {
            layoutVersion = 3;
            gunArm = true;
            keyHud = false;
            hudModel = false;
        }
        if (swordModel == null || swordModel.length != 6) swordModel = new int[]{0, 1, 2, 3, 4, 5};
        for (int i = 0; i < 6; i++) swordModel[i] = cl(swordModel[i], 0, 10);
        zoomFov = cl(zoomFov, 30, 70);
        timeHour = cl(timeHour, 0, 23);
        skyPreset = cl(skyPreset, 0, SKY_NAMES.length - 1);
        vmX = cl(vmX, -50, 50); vmY = cl(vmY, -50, 50); vmZ = cl(vmZ, -50, 50);
        vmScale = cl(vmScale, 50, 150); vmRot = cl(vmRot, -30, 30); gunPitch = cl(gunPitch, -45, 45);
        if (panelX == null || panelX.length != 7) panelX = new int[]{-1, -1, -1, -1, -1, -1, -1};
        if (panelY == null || panelY.length != 7) panelY = new int[]{-1, -1, -1, -1, -1, -1, -1};
        if (panelCollapsed == null || panelCollapsed.length != 7) panelCollapsed = new boolean[7];
        equipSpeed = cl(equipSpeed, 50, 200);
        ringSpeed = cl(ringSpeed, 1, 10);
        themeRGB &= 0xFFFFFF;
        auraStyle = cl(auraStyle, 0, AURA_STYLES.length - 1);
        auraColor = cl(auraColor, 0, COLORS.length - 1);
        auraMode = cl(auraMode, 0, AURA_MODES.length - 1);
        auraDensity = cl(auraDensity, 1, 8);
    }
}
