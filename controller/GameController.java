package controller;

import java.awt.CardLayout;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import javax.swing.JPanel;
import javax.swing.Timer;
import model.GameState;
import model.LevelData;
import model.LevelEvaluator;
import model.LevelManager;
import model.Player;
import model.PolluterNPC;
import model.ProfileManager;
import model.ProfileStorage;
import model.TaskChain;
import model.TrashItem;
import model.TrashType;
import model.UserProfile;
import view.Effects;
import view.GamePanel;
import view.MenuPanel;
import view.SceneRenderer;
import view.SortingAnimator;
import view.StatsPanel;

public class GameController {

    public static final int TICKS_PER_SECOND = 62;

    private static final String[] OPERATORS = {"+", "-", "x", ":"};
    private static final String[] SKILL_NAMES = {"Toplama", "Çıkarma", "Çarpma", "Bölme",
        "Harf Gözü", "Kelime Ustası", "Yazım Dedektifi"};
    private static final Color GOLD = new Color(230, 170, 0);
    private static final Color GREEN = new Color(40, 160, 60);
    private static final int ENTRY_Y = (LevelManager.ROAD_TOP + LevelManager.ROAD_BOTTOM) / 2 - Player.HEIGHT / 2;

    private LevelManager levelManager;
    private LevelEvaluator levelEvaluator;
    private ProfileManager profileManager;
    private ProfileStorage profileStorage;

    private JPanel cards;
    private CardLayout cardLayout;
    private MenuPanel menuPanel;
    private StatsPanel statsPanel;
    private GamePanel gamePanel;

    private SortingAnimator sortingAnimator; //ayrıştırma animasyon
    private Effects effects; 
    private SceneRenderer sceneRenderer;
    private TaskChain taskChain; 
    private Player player;
    private PolluterNPC polluter;

    private GameState currentState; // 7 aşama
    private LevelData currentLevel;
    private ArrayList<TrashItem> allTrash = new ArrayList<>();
    private ArrayList<TrashItem> visibleTrash = new ArrayList<>();
    private ArrayList<TrashItem> collectedTrash = new ArrayList<>();

    private Timer gameTimer;
    private Timer messageTimer; // uyarı yazısı

    private int timeLimit, remainingTicks, usedTicks, stateTicks;
    private int mistakeCount, stars, levelScore, runScore, lives;
    private int adjustCount, streak;
    private int sortP, sortG, sortPa, sortO;
    private int nextThrowIndex; // çöp indeks

    private TrashItem lastWrongItem;
    private boolean showWarning, levelSaved, recordAnnounced, tourComplete, newRecord;

    public GameController(JPanel cards, CardLayout cardLayout, MenuPanel menu, StatsPanel stats, GamePanel game) {
        this.cards = cards;
        this.cardLayout = cardLayout;
        this.menuPanel = menu;
        this.statsPanel = stats;
        this.gamePanel = game;

        levelManager = new LevelManager();
        levelEvaluator = new LevelEvaluator();
        profileManager = new ProfileManager();
        profileStorage = new ProfileStorage();
        sortingAnimator = new SortingAnimator();
        effects = new Effects();
        sceneRenderer = new SceneRenderer();
        player = new Player(-Player.WIDTH - 10, ENTRY_Y);
        polluter = new PolluterNPC(-40, 270, 3);
        currentState = GameState.MISSION_BRIEFING;

        profileManager.setProfiles(profileStorage.load());
        menuPanel.setExistingUsers(profileManager.getAllUsernames());
        gamePanel.setEffects(effects);
        gamePanel.setScene(sceneRenderer);

        gameTimer = new Timer(16, e -> tick());
        messageTimer = new Timer(1500, e -> gamePanel.setStatusMessage(""));
        messageTimer.setRepeats(false);

        menuPanel.addStartListener(e -> startGame());
        menuPanel.addStatsListener(e -> showStats());
        menuPanel.addExitListener(e -> {
            profileStorage.save(profileManager.getAllProfiles());
            System.exit(0);
        });
        statsPanel.addBackListener(e -> showMenu());
    }

    private void startGame() {
        UserProfile profile = profileManager.loginOrCreate(menuPanel.getEnteredUsername());
        if (profile == null) {
            menuPanel.showFeedback("Önce adını yazmalısın!");
            return;
        }
        menuPanel.showFeedback(" ");
        profileStorage.save(profileManager.getAllProfiles());

        runScore = 0;
        lives = 3;
        recordAnnounced = false;
        newRecord = false;
        tourComplete = false;
        levelManager.resetToFirstPark();
        loadPark();

        cardLayout.show(cards, "game"); // oyun ekranına geçiş
        gamePanel.clearInputFlags(); // // tuş sııfrılama
        gamePanel.requestFocusInWindow(); 
        gameTimer.start();
    }

    private void showStats() {
        UserProfile active = profileManager.getActiveProfile();
        statsPanel.refreshStats(profileManager.getAllProfiles(), active == null ? null : active.getUsername());
        cardLayout.show(cards, "stats");
    }

    private void showMenu() {
        menuPanel.setExistingUsers(profileManager.getAllUsernames());
        cardLayout.show(cards, "menu");
    }

    private void loadPark() {
        currentLevel = levelManager.getCurrentPark(GamePanel.WIDTH, GamePanel.HEIGHT, GamePanel.HUD_HEIGHT); // next bölüm mission ve atık üretimi
        allTrash = new ArrayList<>(currentLevel.getTrashItems()); // atık kopyalama
        visibleTrash.clear();
        collectedTrash.clear();

        String category = currentLevel.getCategory();
        boolean onlyGrows = "Toplama".equals(category) || "Çarpma".equals(category);
        taskChain = new TaskChain(currentLevel.getMode(), currentLevel.getTargetValue(),
                currentLevel.getTargetWord(), currentLevel.getTargetCount(), onlyGrows);

        String word = currentLevel.getTargetWord();
        int wordLength = (word == null) ? 0 : word.length();
        timeLimit = levelManager.getTimeLimit(category, currentLevel.getTier(), wordLength); // süre beilrleme
        remainingTicks = timeLimit * TICKS_PER_SECOND;

        mistakeCount = 0;
        usedTicks = 0;
        levelScore = 0;
        streak = 0;
        adjustCount = 0;
        stars = 0;
        nextThrowIndex = 0;
        lastWrongItem = null;
        showWarning = false;
        levelSaved = false;
        effects.clear();
        sceneRenderer.setPark(currentLevel.getParkNumber()); // numaraya göre mekan

        UserProfile profile = profileManager.getActiveProfile();
        if (profile.hasSkill(UserProfile.SKILL_WORD) && "Kelime".equals(category) && word != null && !word.isEmpty()) {
            String first = word.substring(0, 1);
            for (int i = 0; i < allTrash.size(); i++) {
                TrashItem t = allTrash.get(i);
                if ("LETTER".equals(t.getKind()) && t.isTarget() && first.equals(t.getLabel())) {
                    allTrash.remove(i);
                    taskChain.prefillLetter();
                    break;
                }
            }
        }

        player.resetPosition(-Player.WIDTH - 10, ENTRY_Y);
        polluter.reset(-40, 270);
        changeState(GameState.MISSION_BRIEFING);
    }

    private void changeState(GameState state) {
        currentState = state;
        stateTicks = 0;
    }

    private void tick() {
        stateTicks++;
        effects.update();
        player.updateAnim();
        boolean walking = currentState == GameState.PLAYING || currentState == GameState.CLEANUP;
        boolean moving = walking && (gamePanel.isUp() || gamePanel.isDown() || gamePanel.isLeft() || gamePanel.isRight());
        sceneRenderer.update(player.getX(), player.getY(), moving);

        if (gamePanel.consumeEscape()) {
            if (currentState != GameState.RUN_END) {
                endRun();
            }
            gameTimer.stop();
            messageTimer.stop();
            gamePanel.setStatusMessage("");
            showMenu();
            return;
        }

        boolean confirm = gamePanel.consumeConfirm();
        boolean undo = gamePanel.consumeUndo();
        int adjust = gamePanel.consumeAdjust();
        int opKey = gamePanel.consumeOperatorKey();

        switch (currentState) {
            case MISSION_BRIEFING:
                if (confirm) {
                    changeState(GameState.POLLUTER_SCENE);
                }
                break;
            case POLLUTER_SCENE:
                updatePolluterScene(confirm);
                break;
            case PLAYING:
                updatePlaying(undo, adjust, opKey);
                break;
            case LEVEL_RESULT:
                updateLevelResult(confirm);
                break;
            case CLEANUP:
                updateCleanup(confirm);
                break;
            case SORTING_END:
                updateSorting(confirm);
                break;
            case RUN_END:
                if (confirm) {
                    gameTimer.stop();
                    showStats();
                    return;
                }
                break;
            default:
                break;
        }

        render();
    }

    private void updatePolluterScene(boolean confirm) {
        if (polluter.update(GamePanel.WIDTH, allTrash.size()) && nextThrowIndex < allTrash.size()) {
            TrashItem t = allTrash.get(nextThrowIndex++);
            t.startThrow(polluter.getX(), polluter.getY());
            visibleTrash.add(t);
        }
        if (polluter.isFinished()) {
            while (nextThrowIndex < allTrash.size()) {
                visibleTrash.add(allTrash.get(nextThrowIndex++));
            }
        }

        boolean allLanded = true;
        for (TrashItem t : visibleTrash) {
            if (t.updateAnim()) {
                effects.dust(t.getX() + t.getWidth() / 2, t.getY() + t.getHeight());
            }
            if (!t.isLanded()) {
                allLanded = false;
            }
        }

        if (polluter.isFinished() && allLanded) {
            if (player.getX() < GamePanel.PLAYER_ENTRY_X) {
                walkPlayerIn();
            } else if (confirm) {
                changeState(GameState.PLAYING);
            }
        }
    }

    private void walkPlayerIn() {
        if (player.getX() < 0) {
            player.resetPosition(player.getX() + Player.SPEED, ENTRY_Y);
        } else {
            player.move(false, false, false, true, GamePanel.WIDTH, GamePanel.HEIGHT, GamePanel.HUD_HEIGHT);
        }
    }

    private void updatePlaying(boolean undo, int adjust, int opKey) {
        player.move(gamePanel.isUp(), gamePanel.isDown(), gamePanel.isLeft(), gamePanel.isRight(),
                GamePanel.WIDTH, GamePanel.HEIGHT, GamePanel.HUD_HEIGHT);
        remainingTicks--;
        usedTicks++;
        applySkillHints();

        TrashItem touching = findTouching();

        if (adjust != 0) {
            if (touching != null && touching.canAdjust(adjust)) {
                touching.adjust(adjust);
                adjustCount++;
                effects.floatText(touching.getX() + touching.getWidth() / 2, touching.getY() - 8,
                        adjust > 0 ? "+1" : "−1", new Color(40, 120, 220));
            } else if (touching == null) {
                showMessage("Ayarlamak için bir sayının ya da harfin üstüne çık!");
            } else {
                showMessage("Bu atık daha fazla değişemez");
            }
        }

        if (opKey >= 1 && opKey <= 4 && "MATH".equals(currentLevel.getMode())) {
            UserProfile profile = profileManager.getActiveProfile();
            if (profile.hasSkill(opKey - 1)) {
                String op = OPERATORS[opKey - 1];
                int code = taskChain.addVirtualOperator(op);
                if (code == TaskChain.ACCEPTED || code == TaskChain.COMPLETE) {
                    effects.floatText(player.getX() + Player.WIDTH / 2, player.getY() - 20, op, GOLD);
                    player.openLid();
                } else {
                    registerMistake(null, code);
                }
            } else {
                showMessage("Bu işareti henüz kazanmadın!");
            }
        }

        if (undo) {
            TrashItem back = taskChain.undo();
            if (back != null) {
                back.setCollected(false);
                collectedTrash.remove(back);
                dropBesidePlayer(back);
                visibleTrash.add(back);
                lastWrongItem = back;
            }
        }

        boolean touchedAny = false;
        Iterator<TrashItem> it = visibleTrash.iterator();
        while (it.hasNext()) {
            TrashItem t = it.next();
            if (!t.isLanded() || !t.getBounds().intersects(player.getBounds())) {
                continue;
            }
            touchedAny = true;
            int code = taskChain.tryAdd(t);
            if (code == TaskChain.ACCEPTED || code == TaskChain.COMPLETE) {
                t.setCollected(true);
                t.setHighlight(false);
                collectedTrash.add(t);
                it.remove();
                int cx = t.getX() + t.getWidth() / 2;
                int cy = t.getY() + t.getHeight() / 2;
                effects.burst(cx, cy, t.getType().getColor(), 18);
                effects.fly(t.getLabel(), t.getType().getColor(), cx, cy, GamePanel.WIDTH / 2, GamePanel.CHAIN_BAR_Y + 50);
                effects.floatText(cx, cy - 20, "✓", GREEN);
                player.openLid();
                lastWrongItem = null;
                streak++;
                if (streak % 3 == 0) {
                    levelScore += LevelEvaluator.STREAK_BONUS;
                    effects.floatText(cx, cy - 45, "Seri ×" + streak + "! +" + LevelEvaluator.STREAK_BONUS, GOLD);
                    effects.burst(cx, cy, GOLD, 10);
                }
                if (code == TaskChain.COMPLETE) {
                    break;
                }
            } else {
                registerMistake(t, code);
            }
        }
        if (!touchedAny) {
            lastWrongItem = null;
        }

        if (taskChain.isComplete()) {
            completeTask();
        } else if (remainingTicks <= 0) {
            timeUp();
        }
    }

    private TrashItem findTouching() {
        for (TrashItem t : visibleTrash) {
            if (t.isLanded() && t.getBounds().intersects(player.getBounds())) {
                return t;
            }
        }
        return null;
    }

    private void registerMistake(TrashItem item, int code) {
        if (item != null && item == lastWrongItem) {
            return;
        }
        lastWrongItem = item;
        mistakeCount++;
        streak = 0;
        effects.shake();
        showMessage(levelEvaluator.getHint(code, currentLevel.getCategory(), taskChain.getNextLetter()));
    }

    private void dropBesidePlayer(TrashItem t) {
        int x = player.getX() - t.getWidth() - 12;
        if (x < 5) {
            x = player.getX() + Player.WIDTH + 12;
        }
        x = Math.min(GamePanel.WIDTH - t.getWidth() - 5, x);
        int y = Math.max(GamePanel.HUD_HEIGHT + 55, Math.min(GamePanel.HEIGHT - t.getHeight() - 5, player.getY()));
        t.setPosition(x, y);
    }

    private void applySkillHints() {
        UserProfile profile = profileManager.getActiveProfile();
        String category = currentLevel.getCategory();
        String mode = currentLevel.getMode();

        if ("Kelime".equals(category) && profile.hasSkill(UserProfile.SKILL_LETTER)) {
            String next = taskChain.getNextLetter();
            for (TrashItem t : visibleTrash) {
                t.setHighlight(next != null && t.isTarget() && next.equals(t.getLabel()));
            }
        }

        if ("PICK".equals(mode) && profile.hasSkill(UserProfile.SKILL_SPELL)) {
            boolean wrongIsTarget = "Hata Avı".equals(category);
            boolean shaking = usedTicks <= 2 * TICKS_PER_SECOND;
            for (TrashItem t : visibleTrash) {
                boolean misspelled = (t.isTarget() == wrongIsTarget);
                if (misspelled) {
                    t.setHighlight(shaking);
                    if (shaking) {
                        int dx = (usedTicks % 2 == 1) ? 2 : -2;
                        t.setPosition(t.getX() + dx, t.getY());
                    }
                }
            }
        }
    }

    private void completeTask() {
        levelScore += levelEvaluator.chainPoints(taskChain.getElementCount())
                + levelEvaluator.masterBonus(taskChain.getNumberCount())
                + levelEvaluator.noAdjustBonus(adjustCount);
        stars = levelEvaluator.calculateStars(mistakeCount, usedTicks / TICKS_PER_SECOND, timeLimit);
        levelScore += levelEvaluator.starPoints(stars);
        effects.confetti(GamePanel.WIDTH);

        UserProfile profile = profileManager.getActiveProfile();
        String category = currentLevel.getCategory();
        ArrayList<Integer> earned = new ArrayList<>();
        if ("MATH".equals(currentLevel.getMode())) {
            ArrayList<String> ops = new ArrayList<>();
            for (TrashItem t : collectedTrash) {
                if ("OPERATOR".equals(t.getKind()) && !ops.contains(t.getLabel())) {
                    ops.add(t.getLabel());
                }
            }
            for (String op : ops) {
                earned.add(levelEvaluator.skillForCategory(category, op));
            }
        } else {
            earned.add(levelEvaluator.skillForCategory(category, ""));
        }
        for (int skill : earned) {
            if (skill >= 0 && skill < UserProfile.SKILL_COUNT && !profile.hasSkill(skill)) {
                profile.unlockSkill(skill);
                effects.badge(SKILL_NAMES[skill]);
            }
        }

        for (TrashItem t : visibleTrash) {
            t.setHighlight(false);
        }
        showWarning = false;
        changeState(GameState.LEVEL_RESULT);
    }

    private void timeUp() {
        lives--;
        if (lives <= 0) {
            effects.leafFall(427, 20);
            tourComplete = false;
            endRun();
            changeState(GameState.RUN_END);
        } else {
            loadPark();
            effects.leafFall(420 + lives * 24 + 7, 20);
            effects.floatText(GamePanel.WIDTH / 2, 70, "Süre doldu, tekrar deneyelim!", new Color(230, 90, 40));
        }
    }

    private void updateLevelResult(boolean confirm) {
        if (!confirm) {
            return;
        }
        if (!showWarning) {
            showWarning = true;
        } else if (remainingTicks > 0 && !visibleTrash.isEmpty()) {
            changeState(GameState.CLEANUP);
        } else {
            if (visibleTrash.isEmpty() && remainingTicks > 0) {
                levelScore += levelEvaluator.cleanBonus(remainingTicks / TICKS_PER_SECOND);
            }
            startSorting();
        }
    }

    private void updateCleanup(boolean confirm) {
        player.move(gamePanel.isUp(), gamePanel.isDown(), gamePanel.isLeft(), gamePanel.isRight(),
                GamePanel.WIDTH, GamePanel.HEIGHT, GamePanel.HUD_HEIGHT);
        remainingTicks--;

        Iterator<TrashItem> it = visibleTrash.iterator();
        while (it.hasNext()) {
            TrashItem t = it.next();
            if (t.isLanded() && t.getBounds().intersects(player.getBounds())) {
                it.remove();
                t.setCollected(true);
                collectedTrash.add(t);
                levelScore += LevelEvaluator.CLEANUP_POINTS;
                int cx = t.getX() + t.getWidth() / 2;
                int cy = t.getY() + t.getHeight() / 2;
                effects.fly(t.getLabel(), t.getType().getColor(), cx, cy, player.getBinX(), player.getBinY());
                effects.floatText(cx, cy - 20, "+" + LevelEvaluator.CLEANUP_POINTS, GREEN);
                player.openLid();
            }
        }

        if (visibleTrash.isEmpty()) {
            int bonus = levelEvaluator.cleanBonus(Math.max(0, remainingTicks) / TICKS_PER_SECOND);
            levelScore += bonus;
            effects.burst(player.getBinX(), player.getBinY(), new Color(60, 175, 85), 30);
            effects.floatText(GamePanel.WIDTH / 2, 160, "Park tertemiz! +" + bonus, GOLD);
            startSorting();
        } else if (remainingTicks <= 0 || confirm) {
            startSorting();
        }
    }

    private void startSorting() {
        int p = 0;
        int g = 0;
        int pa = 0;
        int o = 0;
        ArrayList<String> facts = new ArrayList<>();
        for (TrashItem t : visibleTrash) {
            TrashType type = t.getType();
            if (type == TrashType.PLASTIC) {
                p++;
            } else if (type == TrashType.GLASS) {
                g++;
            } else if (type == TrashType.PAPER) {
                pa++;
            } else {
                o++;
            }
            String fact = levelEvaluator.getDecayFact(type);
            if (!facts.contains(fact)) {
                facts.add(fact);
            }
        }
        gamePanel.setLeftoverData(p, g, pa, o, facts);
        gamePanel.setStatusMessage("");

        sortP = 0;
        sortG = 0;
        sortPa = 0;
        sortO = 0;
        levelSaved = false;
        sortingAnimator.start(collectedTrash);
        changeState(GameState.SORTING_END);
    }

    private void updateSorting(boolean confirm) {
        UserProfile profile = profileManager.getActiveProfile();

        if (sortingAnimator.update()) {
            TrashType type = sortingAnimator.getLastSortedType();
            profile.addRecycledItem(type);
            if (type == TrashType.PLASTIC) {
                sortP++;
            } else if (type == TrashType.GLASS) {
                sortG++;
            } else if (type == TrashType.PAPER) {
                sortPa++;
            } else {
                sortO++;
            }
            effects.burst(sortingAnimator.getBinCenterX(type, GamePanel.WIDTH),
                    sortingAnimator.getBinTopY(GamePanel.HEIGHT), type.getColor(), 20);
        }

        if (sortingAnimator.isFinished() && !levelSaved) {
            levelScore *= currentLevel.getTier();
            runScore += levelScore;
            profile.addScore(levelScore);
            profile.updateHighestPark(currentLevel.getParkNumber());
            profileStorage.save(profileManager.getAllProfiles());
            levelSaved = true;
            effects.floatText(GamePanel.WIDTH / 2 - 140, 330, "+" + levelScore + " puan", GOLD);
            if (runScore > profile.getBestScore() && !recordAnnounced) {
                effects.floatText(GamePanel.WIDTH / 2 + 140, 330, "Yeni rekor!", GOLD);
                effects.confetti(GamePanel.WIDTH);
                recordAnnounced = true;
            }
        }

        if (levelSaved && confirm) {
            if (!levelManager.hasNextPark()) {
                tourComplete = true;
                endRun();
                sceneRenderer.celebrate();
                changeState(GameState.RUN_END);
            } else {
                levelManager.nextPark();
                loadPark();
                int park = levelManager.getCurrentPark();
                if ((park == 6 || park == 11) && lives < 3) {
                    lives++;
                    effects.floatText(GamePanel.WIDTH / 2, 70, "Yaprak kazandın!", GREEN);
                    effects.burst(420 + (lives - 1) * 24 + 7, 20, GREEN, 16);
                }
            }
        }
    }

    private void endRun() {
        UserProfile profile = profileManager.getActiveProfile();
        if (profile == null) {
            return;
        }
        int before = profile.getBestScore();
        profile.updateBestScore(runScore);
        newRecord = runScore > before;
        profile.updateHighestPark(levelManager.getCurrentPark());
        profileStorage.save(profileManager.getAllProfiles());
    }

    private void showMessage(String message) {
        gamePanel.setStatusMessage(message);
        messageTimer.restart();
    }

    private void render() {
        UserProfile profile = profileManager.getActiveProfile();
        String name = (profile == null) ? "" : profile.getUsername();
        int best = (profile == null) ? 0 : profile.getBestScore();
        String skills = (profile == null) ? "0000000" : profile.getSkills();
        int seconds = (Math.max(0, remainingTicks) + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;

        gamePanel.setRenderData(currentState, currentLevel, player, polluter, visibleTrash, name);
        gamePanel.setHudData(seconds, mistakeCount, runScore, best, lives, streak);
        gamePanel.setChainData(taskChain == null ? "" : taskChain.getDisplayText(), skills);
        gamePanel.setResultData(stars, showWarning, visibleTrash.size(), stateTicks);
        gamePanel.setSortingData(sortingAnimator, sortP, sortG, sortPa, sortO);
        gamePanel.setRunEndData(tourComplete, runScore, levelManager.getCurrentPark(), newRecord);
        gamePanel.repaint();
    }
}
