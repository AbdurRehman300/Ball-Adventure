
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GamePanel extends JPanel implements ActionListener {

    private static final int WIDTH = 900;
    private static final int HEIGHT = 600;

    private static final int MENU = 0;
    private static final int PLAYING = 1;
    private static final int LEVEL_COMPLETE = 2;
    private static final int GAME_OVER = 3;
    private static final int WIN = 4;

    private static final int JOURNEY = 0;
    private static final int SURVIVAL = 1;

    private int gameState = MENU;
    private int gameMode = JOURNEY;

    private final Timer timer;
    private final Random random = new Random();

    // Controls
    private boolean leftPressed;
    private boolean rightPressed;
    private boolean jumpRequested;

    // Journey player
    private double playerX;
    private double playerY;
    private double velocityX;
    private double velocityY;

    private final int playerWidth = 38;
    private final int playerHeight = 38;

    private final double moveSpeed = 5.0;
    private final double gravity = 0.65;
    private final double jumpPower = -13.5;

    private boolean onGround;
    private int coyoteTimer;
    private int jumpBufferTimer;

    private final int COYOTE_LIMIT = 9;
    private final int JUMP_BUFFER_LIMIT = 9;

    // General information
    private int level = 1;
    private int score = 0;
    private int lives = 3;
    private int highScore = 0;

    // Journey objects
    private final List<Platform> platforms = new ArrayList<>();
    private final List<Coin> coins = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Spike> spikes = new ArrayList<>();

    private final Rectangle goal = new Rectangle(850, 460, 30, 80);

    // Survival runner
    private double runnerY;
    private double runnerVelocityY;
    private boolean runnerOnGround;

    private double survivalSpeed;
    private int survivalTicks;
    private int survivalDistance;

    private int obstacleTimer;
    private int coinTimer;
    private int survivalFrame;

    private final List<Obstacle> obstacles = new ArrayList<>();
    private final List<RunnerCoin> runnerCoins = new ArrayList<>();

    private final int runnerX = 130;
    private final int runnerSize = 42;
    private final int groundY = 490;

    public GamePanel() {

        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);

        setupControls();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {

                if (gameState == MENU) {

                    int x = e.getX();
                    int y = e.getY();

                    if (x >= 280 && x <= 620 && y >= 280 && y <= 345) {
                        startJourney();
                    }

                    if (x >= 280 && x <= 620 && y >= 365 && y <= 430) {
                        startSurvival();
                    }
                }
            }
        });

        loadJourneyLevel();

        timer = new Timer(16, this);
        timer.start();
    }

    // =====================================
    // CONTROLS
    // =====================================

    private void setupControls() {

        bindKey("LEFT", "left", () -> leftPressed = true);
        bindKey("released LEFT", "leftReleased", () -> leftPressed = false);

        bindKey("A", "leftA", () -> leftPressed = true);
        bindKey("released A", "leftAReleased", () -> leftPressed = false);

        bindKey("RIGHT", "right", () -> rightPressed = true);
        bindKey("released RIGHT", "rightReleased", () -> rightPressed = false);

        bindKey("D", "rightD", () -> rightPressed = true);
        bindKey("released D", "rightDReleased", () -> rightPressed = false);

        // Jump controls for BOTH game modes
        bindKey("SPACE", "jump", this::handleJump);
        bindKey("UP", "jumpUp", this::handleJump);
        bindKey("W", "jumpW", this::handleJump);

        bindKey("ENTER", "enter", this::handleEnter);
        bindKey("R", "restart", this::restartGame);
        bindKey("ESCAPE", "menu", this::returnToMenu);

        bindKey("1", "journey", this::startJourney);
        bindKey("2", "survival", this::startSurvival);
    }

    private void bindKey(String key, String name, Runnable action) {

        getInputMap(WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(key), name);

        getActionMap().put(name, new AbstractAction() {

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // NEW METHOD: Handles jumping in both modes
    private void handleJump() {

        if (gameState != PLAYING) {
            return;
        }

        if (gameMode == SURVIVAL) {

            jumpRunner();

        } else {

            jumpRequested = true;
        }
    }

    private void handleEnter() {

        if (gameState == MENU) {
            startJourney();
        } else if (gameState == LEVEL_COMPLETE) {
            nextLevel();
        } else if (gameState == GAME_OVER || gameState == WIN) {
            returnToMenu();
        }
    }

    // =====================================
    // GAME MODES
    // =====================================

    private void startJourney() {

        gameMode = JOURNEY;

        level = 1;
        score = 0;
        lives = 3;

        loadJourneyLevel();

        gameState = PLAYING;
        requestFocusInWindow();
    }

    private void startSurvival() {

        gameMode = SURVIVAL;

        score = 0;
        lives = 1;

        survivalSpeed = 6;
        survivalTicks = 0;
        survivalDistance = 0;
        survivalFrame = 0;

        obstacleTimer = 70;
        coinTimer = 100;

        runnerY = groundY - runnerSize;
        runnerVelocityY = 0;
        runnerOnGround = true;

        obstacles.clear();
        runnerCoins.clear();

        platforms.clear();
        coins.clear();
        enemies.clear();
        spikes.clear();

        gameState = PLAYING;
        requestFocusInWindow();
    }

    private void returnToMenu() {

        gameState = MENU;

        leftPressed = false;
        rightPressed = false;
        jumpRequested = false;

        repaint();
    }

    private void restartGame() {

        if (gameMode == SURVIVAL) {
            startSurvival();
        } else {
            startJourney();
        }
    }

    // =====================================
    // JOURNEY MODE: 20 LEVELS
    // =====================================

    private void loadJourneyLevel() {

        platforms.clear();
        coins.clear();
        enemies.clear();
        spikes.clear();

        playerX = 40;
        playerY = 502;

        velocityX = 0;
        velocityY = 0;

        onGround = false;
        coyoteTimer = 0;
        jumpBufferTimer = 0;

        jumpRequested = false;
        leftPressed = false;
        rightPressed = false;

        goal.setBounds(850, 460, 30, 80);

        platforms.add(new Platform(0, 540, 300, 60));
        platforms.add(new Platform(390, 540, 230, 60));
        platforms.add(new Platform(710, 540, 190, 60));

        int pattern = (level - 1) % 5;
        int difficulty = (level - 1) / 5;

        if (pattern == 0) {

            platforms.add(new Platform(210, 440, 120, 20));
            platforms.add(new Platform(430, 370, 120, 20));
            platforms.add(new Platform(650, 440, 110, 20));

        } else if (pattern == 1) {

            platforms.add(new Platform(150, 450, 100, 20));
            platforms.add(new Platform(310, 380, 110, 20));
            platforms.add(new Platform(490, 310, 110, 20));
            platforms.add(new Platform(680, 420, 100, 20));

        } else if (pattern == 2) {

            platforms.add(new Platform(120, 455, 100, 20));
            platforms.add(new Platform(270, 380, 100, 20));
            platforms.add(new Platform(420, 305, 100, 20));
            platforms.add(new Platform(570, 380, 100, 20));
            platforms.add(new Platform(720, 455, 100, 20));

        } else if (pattern == 3) {

            platforms.add(new Platform(100, 460, 110, 20));
            platforms.add(new Platform(280, 400, 100, 20));
            platforms.add(new Platform(450, 340, 100, 20));
            platforms.add(new Platform(620, 400, 100, 20));
            platforms.add(new Platform(760, 460, 100, 20));

        } else {

            platforms.add(new Platform(130, 460, 90, 20));
            platforms.add(new Platform(280, 390, 90, 20));
            platforms.add(new Platform(430, 320, 90, 20));
            platforms.add(new Platform(580, 390, 90, 20));
            platforms.add(new Platform(730, 460, 90, 20));
        }

        for (Platform p : platforms) {

            if (p.bounds.y < 540) {
                addCoins(p.bounds.x + 15, p.bounds.y - 45, 2 + difficulty);
            }
        }

        int enemyCount = 1 + difficulty + pattern % 2;

        for (int i = 0; i < enemyCount; i++) {

            int x = 400 + i * 140;

            if (x > 820) {
                x = 750;
            }

            enemies.add(new Enemy(
                    x, 502,
                    Math.min(880, x + 100),
                    2 + difficulty
            ));
        }

        for (int i = 0; i < 1 + difficulty; i++) {

            int x = 280 + i * 180;

            if (x < 820) {
                spikes.add(new Spike(x, 520, 50, 20));
            }
        }
    }

    private void addCoins(int x, int y, int count) {

        for (int i = 0; i < count; i++) {
            coins.add(new Coin(x + i * 28, y));
        }
    }

    // =====================================
    // SURVIVAL MODE: ENDLESS RUNNER
    // =====================================

    private void updateSurvival() {

        survivalFrame++;

        // Distance score
        survivalTicks++;

        if (survivalTicks >= 4) {

            survivalTicks = 0;
            survivalDistance++;

            score++;
            highScore = Math.max(highScore, score);
        }

        // Increase speed gradually
        if (survivalFrame % 500 == 0) {
            survivalSpeed += 0.5;
        }

        // Runner gravity
        runnerVelocityY += 0.7;

        if (runnerVelocityY > 16) {
            runnerVelocityY = 16;
        }

        runnerY += runnerVelocityY;

        if (runnerY >= groundY - runnerSize) {

            runnerY = groundY - runnerSize;
            runnerVelocityY = 0;
            runnerOnGround = true;
        }

        // Spawn obstacles
        obstacleTimer--;

        if (obstacleTimer <= 0) {

            int type = random.nextInt(3);

            int x = WIDTH + 20;

            if (type == 0) {

                obstacles.add(new Obstacle(x, groundY - 45, 25, 45, false));

            } else if (type == 1) {

                obstacles.add(new Obstacle(x, groundY - 65, 38, 65, false));

            } else {

                obstacles.add(new Obstacle(x, groundY - 105, 48, 30, true));
            }

            obstacleTimer = 65 + random.nextInt(65);
        }

        // Spawn coins
        coinTimer--;

        if (coinTimer <= 0) {

            int y = groundY - 100 - random.nextInt(100);

            runnerCoins.add(new RunnerCoin(WIDTH + 20, y));

            coinTimer = 90 + random.nextInt(80);
        }

        // Move obstacles
        Iterator<Obstacle> obstacleIterator = obstacles.iterator();

        while (obstacleIterator.hasNext()) {

            Obstacle obstacle = obstacleIterator.next();

            obstacle.bounds.x -= (int) survivalSpeed;

            if (obstacle.bounds.x + obstacle.bounds.width < 0) {
                obstacleIterator.remove();
            }
        }

        // Move coins
        Iterator<RunnerCoin> coinIterator = runnerCoins.iterator();

        while (coinIterator.hasNext()) {

            RunnerCoin coin = coinIterator.next();

            coin.bounds.x -= (int) survivalSpeed;

            Rectangle runnerBounds = getRunnerBounds();

            if (runnerBounds.intersects(coin.bounds)) {

                score += 20;
                highScore = Math.max(highScore, score);

                coinIterator.remove();

            } else if (coin.bounds.x < -30) {

                coinIterator.remove();
            }
        }

        // Collision with obstacles
        Rectangle runnerBounds = getRunnerBounds();

        for (Obstacle obstacle : obstacles) {

            if (runnerBounds.intersects(obstacle.bounds)) {

                gameState = GAME_OVER;
                highScore = Math.max(highScore, score);
                return;
            }
        }
    }

    private Rectangle getRunnerBounds() {

        return new Rectangle(
                runnerX + 5,
                (int) runnerY + 5,
                runnerSize - 10,
                runnerSize - 8
        );
    }

    // Survival jump
    private void jumpRunner() {

        if (gameState == PLAYING && gameMode == SURVIVAL) {

            if (runnerOnGround) {

                runnerVelocityY = -14;
                runnerOnGround = false;
            }
        }
    }

    // =====================================
    // GAME LOOP
    // =====================================

    @Override
    public void actionPerformed(ActionEvent e) {

        if (gameState == PLAYING) {

            if (gameMode == JOURNEY) {
                updateJourney();
            } else {
                updateSurvival();
            }
        }

        repaint();
    }

    // =====================================
    // JOURNEY PHYSICS
    // =====================================

    private void updateJourney() {

        double oldX = playerX;
        double oldY = playerY;

        if (jumpRequested) {
            jumpBufferTimer = JUMP_BUFFER_LIMIT;
            jumpRequested = false;
        } else if (jumpBufferTimer > 0) {
            jumpBufferTimer--;
        }

        if (onGround) {
            coyoteTimer = COYOTE_LIMIT;
        } else if (coyoteTimer > 0) {
            coyoteTimer--;
        }

        if (jumpBufferTimer > 0 && coyoteTimer > 0) {

            velocityY = jumpPower;

            onGround = false;
            coyoteTimer = 0;
            jumpBufferTimer = 0;
        }

        velocityX = 0;

        if (leftPressed) velocityX = -moveSpeed;
        if (rightPressed) velocityX = moveSpeed;

        playerX += velocityX;

        for (Platform p : platforms) {

            Rectangle player = getPlayerBounds();

            boolean verticalOverlap =
                    player.y < p.bounds.y + p.bounds.height
                    && player.y + player.height > p.bounds.y;

            if (!verticalOverlap) continue;

            if (velocityX > 0
                    && oldX + playerWidth <= p.bounds.x
                    && playerX + playerWidth > p.bounds.x) {

                playerX = p.bounds.x - playerWidth;

            } else if (velocityX < 0
                    && oldX >= p.bounds.x + p.bounds.width
                    && playerX < p.bounds.x + p.bounds.width) {

                playerX = p.bounds.x + p.bounds.width;
            }
        }

        playerX = Math.max(0, Math.min(WIDTH - playerWidth, playerX));

        velocityY += gravity;

        if (velocityY > 15) velocityY = 15;

        playerY += velocityY;
        onGround = false;

        for (Platform p : platforms) {

            Rectangle player = getPlayerBounds();

            boolean horizontalOverlap =
                    player.x < p.bounds.x + p.bounds.width
                    && player.x + player.width > p.bounds.x;

            if (!horizontalOverlap) continue;

            if (velocityY >= 0
                    && oldY + playerHeight <= p.bounds.y
                    && playerY + playerHeight >= p.bounds.y) {

                playerY = p.bounds.y - playerHeight;
                velocityY = 0;
                onGround = true;

            } else if (velocityY < 0
                    && oldY >= p.bounds.y + p.bounds.height
                    && playerY <= p.bounds.y + p.bounds.height) {

                playerY = p.bounds.y + p.bounds.height;
                velocityY = 0;
            }
        }

        // Coins
        Rectangle player = getPlayerBounds();

        Iterator<Coin> coinIterator = coins.iterator();

        while (coinIterator.hasNext()) {

            Coin coin = coinIterator.next();

            if (player.intersects(coin.bounds)) {

                score += 10;
                highScore = Math.max(highScore, score);

                coinIterator.remove();
            }
        }

        // Enemies
        Iterator<Enemy> enemyIterator = enemies.iterator();

        while (enemyIterator.hasNext()) {

            Enemy enemy = enemyIterator.next();
            enemy.update();

            player = getPlayerBounds();

            if (player.intersects(enemy.bounds)) {

                if (velocityY > 0
                        && oldY + playerHeight <= enemy.bounds.y + 12) {

                    enemyIterator.remove();

                    velocityY = -9;
                    score += 50;

                    highScore = Math.max(highScore, score);

                } else {

                    loseJourneyLife();
                    return;
                }
            }
        }

        // Spikes
        player = getPlayerBounds();

        for (Spike spike : spikes) {

            if (player.intersects(spike.bounds)) {

                loseJourneyLife();
                return;
            }
        }

        if (playerY > HEIGHT) {

            loseJourneyLife();
            return;
        }

        if (player.intersects(goal)) {

            score += 100;
            highScore = Math.max(highScore, score);

            gameState = LEVEL_COMPLETE;
        }
    }

    private Rectangle getPlayerBounds() {

        return new Rectangle(
                (int) playerX,
                (int) playerY,
                playerWidth,
                playerHeight
        );
    }

    // =====================================
    // LIVES AND LEVELS
    // =====================================

    private void loseJourneyLife() {

        lives--;

        if (lives <= 0) {

            gameState = GAME_OVER;

        } else {

            playerX = 40;
            playerY = 502;

            velocityX = 0;
            velocityY = 0;

            onGround = false;

            coyoteTimer = 0;
            jumpBufferTimer = 0;
            jumpRequested = false;
        }
    }

    private void nextLevel() {

        if (level < 20) {

            level++;

            loadJourneyLevel();

            gameState = PLAYING;

        } else {

            gameState = WIN;
        }
    }

    // =====================================
    // DRAWING
    // =====================================

    @Override
    protected void paintComponent(Graphics g) {

        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        if (gameState == MENU) {

            drawBackground(g2);
            drawMenu(g2);
            return;
        }

        if (gameMode == JOURNEY) {

            drawJourney(g2);

        } else {

            drawSurvival(g2);
        }

        if (gameState == LEVEL_COMPLETE) {

            drawOverlay(
                    g2,
                    "LEVEL " + level + " COMPLETED!",
                    "Press ENTER for next level"
            );

        } else if (gameState == GAME_OVER) {

            drawOverlay(
                    g2,
                    "GAME OVER",
                    "Score: " + score + "  |  Best: " + highScore + "  |  Press R"
            );

        } else if (gameState == WIN) {

            drawOverlay(
                    g2,
                    "YOU COMPLETED ALL 20 LEVELS!",
                    "Press ENTER to return to menu"
            );
        }
    }

    // =====================================
    // JOURNEY DRAWING
    // =====================================

    private void drawJourney(Graphics2D g2) {

        drawBackground(g2);
        drawPlatforms(g2);
        drawCoins(g2);
        drawSpikes(g2);
        drawEnemies(g2);
        drawGoal(g2);
        drawPlayer(g2);

        g2.setColor(Color.BLACK);
        g2.setFont(new Font("Arial", Font.BOLD, 20));

        g2.drawString("JOURNEY", 390, 30);
        g2.drawString("Score: " + score, 20, 30);
        g2.drawString("Level: " + level + " / 20", 390, 55);
        g2.drawString("Lives: " + lives, 780, 30);

        drawControls(g2);
    }

    // =====================================
    // SURVIVAL DRAWING
    // =====================================

    private void drawSurvival(Graphics2D g2) {

        // Sky
        g2.setPaint(new GradientPaint(
                0, 0, new Color(190, 225, 255),
                0, HEIGHT, new Color(245, 250, 255)
        ));

        g2.fillRect(0, 0, WIDTH, HEIGHT);

        // Sun
        g2.setColor(new Color(255, 220, 80));
        g2.fillOval(730, 65, 80, 80);

        // Clouds
        g2.setColor(Color.WHITE);

        g2.fillOval(100, 100, 75, 35);
        g2.fillOval(130, 85, 70, 45);
        g2.fillOval(165, 100, 75, 35);

        g2.fillOval(530, 160, 75, 35);
        g2.fillOval(560, 145, 70, 45);
        g2.fillOval(595, 160, 75, 35);

        // Distant hills
        g2.setColor(new Color(190, 220, 170));

        g2.fillOval(-100, 360, 400, 200);
        g2.fillOval(250, 390, 400, 170);
        g2.fillOval(600, 360, 400, 200);

        // Ground
        g2.setColor(new Color(110, 80, 50));
        g2.fillRect(0, groundY, WIDTH, HEIGHT - groundY);

        g2.setColor(new Color(70, 160, 60));
        g2.fillRect(0, groundY, WIDTH, 8);

        // Ground markings
        g2.setColor(new Color(220, 200, 160));

        for (int i = 0; i < 20; i++) {

            int x = (i * 100 - survivalFrame * (int) survivalSpeed / 2) % WIDTH;

            if (x < 0) x += WIDTH;

            g2.fillRect(x, groundY + 25, 35, 4);
        }

        // Coins
        for (RunnerCoin coin : runnerCoins) {

            g2.setColor(new Color(255, 190, 0));
            g2.fillOval(
                    coin.bounds.x,
                    coin.bounds.y,
                    coin.bounds.width,
                    coin.bounds.height
            );

            g2.setColor(Color.YELLOW);
            g2.drawOval(
                    coin.bounds.x + 4,
                    coin.bounds.y + 4,
                    12,
                    12
            );
        }

        // Obstacles
        for (Obstacle obstacle : obstacles) {
            drawObstacle(g2, obstacle);
        }

        // Player ball
        drawRunner(g2);

        // HUD
        g2.setColor(Color.BLACK);
        g2.setFont(new Font("Arial", Font.BOLD, 23));

        g2.drawString("SURVIVAL MODE", 25, 35);
        g2.drawString("Score: " + score, 25, 75);
        g2.drawString("Distance: " + survivalDistance, 25, 110);
        g2.drawString("Best: " + highScore, 25, 145);

        g2.setFont(new Font("Arial", Font.PLAIN, 16));

        g2.drawString("Speed: " + String.format("%.1f", survivalSpeed), 750, 35);
        g2.drawString("SPACE = JUMP", 750, 65);
        g2.drawString("ESC = MENU", 750, 90);
    }

    private void drawRunner(Graphics2D g2) {

        int y = (int) runnerY;

        // Shadow
        g2.setColor(new Color(0, 0, 0, 45));
        g2.fillOval(runnerX + 5, groundY - 6, 40, 9);

        // Ball
        g2.setColor(new Color(30, 90, 240));
        g2.fillOval(runnerX, y, runnerSize, runnerSize);

        // Shine
        g2.setColor(Color.CYAN);
        g2.fillOval(runnerX + 7, y + 6, 12, 12);

        // Eye
        g2.setColor(Color.WHITE);
        g2.fillOval(runnerX + 25, y + 11, 8, 9);

        g2.setColor(Color.BLACK);
        g2.fillOval(runnerX + 28, y + 14, 4, 5);
    }

    private void drawObstacle(Graphics2D g2, Obstacle obstacle) {

        Rectangle r = obstacle.bounds;

        if (obstacle.flying) {

            // Flying enemy
            g2.setColor(new Color(70, 70, 85));

            g2.fillOval(r.x, r.y + 5, r.width, 18);

            g2.fillOval(r.x + 8, r.y, 18, 18);

            g2.setColor(Color.WHITE);
            g2.fillOval(r.x + 12, r.y + 5, 5, 5);

            g2.setColor(Color.BLACK);
            g2.fillOval(r.x + 14, r.y + 6, 3, 3);

            g2.setColor(new Color(100, 100, 120));

            g2.fillOval(r.x + 5, r.y + 16, 17, 12);

        } else {

            // Cactus
            g2.setColor(new Color(25, 145, 55));

            g2.fillRoundRect(
                    r.x + r.width / 3,
                    r.y,
                    r.width / 3,
                    r.height,
                    8, 8
            );

            g2.fillRoundRect(
                    r.x,
                    r.y + r.height / 3,
                    r.width / 2,
                    9,
                    8, 8
            );

            g2.fillRoundRect(
                    r.x + r.width / 2,
                    r.y + r.height / 2,
                    r.width / 2,
                    9,
                    8, 8
            );

            g2.fillRoundRect(
                    r.x,
                    r.y + r.height / 3 - 12,
                    9,
                    25,
                    8, 8
            );

            g2.fillRoundRect(
                    r.x + r.width - 9,
                    r.y + r.height / 2 - 12,
                    9,
                    25,
                    8, 8
            );
        }
    }

    // =====================================
    // COMMON DRAWING
    // =====================================

    private void drawBackground(Graphics2D g2) {

        g2.setPaint(new GradientPaint(
                0, 0, new Color(100, 190, 255),
                0, HEIGHT, new Color(220, 245, 255)
        ));

        g2.fillRect(0, 0, WIDTH, HEIGHT);

        g2.setColor(Color.WHITE);

        g2.fillOval(100, 80, 70, 35);
        g2.fillOval(130, 65, 65, 45);
        g2.fillOval(165, 80, 70, 35);

        g2.fillOval(580, 120, 70, 35);
        g2.fillOval(610, 105, 65, 45);
        g2.fillOval(645, 120, 70, 35);

        g2.setColor(new Color(120, 200, 130));

        g2.fillOval(-100, 440, 350, 180);
        g2.fillOval(300, 450, 350, 170);
        g2.fillOval(650, 440, 350, 180);
    }

    private void drawPlatforms(Graphics2D g2) {

        for (Platform p : platforms) {

            g2.setColor(new Color(120, 75, 40));

            g2.fillRoundRect(
                    p.bounds.x,
                    p.bounds.y,
                    p.bounds.width,
                    p.bounds.height,
                    8, 8
            );

            g2.setColor(new Color(30, 190, 70));

            g2.fillRoundRect(
                    p.bounds.x,
                    p.bounds.y,
                    p.bounds.width,
                    10,
                    8, 8
            );
        }
    }

    private void drawPlayer(Graphics2D g2) {

        g2.setColor(new Color(0, 0, 0, 50));

        g2.fillOval(
                (int) playerX + 5,
                (int) playerY + 32,
                30, 8
        );

        g2.setColor(new Color(30, 90, 240));

        g2.fillOval(
                (int) playerX,
                (int) playerY,
                playerWidth,
                playerHeight
        );

        g2.setColor(Color.CYAN);
        g2.fillOval((int) playerX + 7, (int) playerY + 6, 11, 11);

        g2.setColor(Color.WHITE);
        g2.fillOval((int) playerX + 22, (int) playerY + 12, 6, 7);

        g2.setColor(Color.BLACK);
        g2.fillOval((int) playerX + 25, (int) playerY + 14, 3, 4);
    }

    private void drawCoins(Graphics2D g2) {

        for (Coin coin : coins) {

            g2.setColor(new Color(255, 190, 0));

            g2.fillOval(
                    coin.bounds.x,
                    coin.bounds.y,
                    coin.bounds.width,
                    coin.bounds.height
            );

            g2.setColor(new Color(255, 240, 100));

            g2.drawOval(
                    coin.bounds.x + 4,
                    coin.bounds.y + 4,
                    coin.bounds.width - 8,
                    coin.bounds.height - 8
            );
        }
    }

    private void drawEnemies(Graphics2D g2) {

        for (Enemy enemy : enemies) {

            g2.setColor(new Color(210, 40, 40));

            g2.fillRoundRect(
                    enemy.bounds.x,
                    enemy.bounds.y,
                    enemy.bounds.width,
                    enemy.bounds.height,
                    12, 12
            );

            g2.setColor(Color.WHITE);

            g2.fillOval(enemy.bounds.x + 6, enemy.bounds.y + 8, 8, 8);
            g2.fillOval(enemy.bounds.x + 21, enemy.bounds.y + 8, 8, 8);

            g2.setColor(Color.BLACK);

            g2.fillOval(enemy.bounds.x + 9, enemy.bounds.y + 10, 4, 4);
            g2.fillOval(enemy.bounds.x + 24, enemy.bounds.y + 10, 4, 4);
        }
    }

    private void drawSpikes(Graphics2D g2) {

        g2.setColor(Color.DARK_GRAY);

        for (Spike spike : spikes) {

            int x = spike.bounds.x;
            int y = spike.bounds.y;
            int w = spike.bounds.width;

            int count = Math.max(1, w / 20);

            for (int i = 0; i < count; i++) {

                int startX = x + i * 20;

                int[] xs = {startX, startX + 10, startX + 20};
                int[] ys = {y + 20, y, y + 20};

                g2.fillPolygon(xs, ys, 3);
            }
        }
    }

    private void drawGoal(Graphics2D g2) {

        g2.setColor(Color.BLACK);
        g2.fillRect(goal.x + 5, goal.y, 5, goal.height);

        g2.setColor(Color.ORANGE);

        int[] xPoints = {goal.x + 10, goal.x + 38, goal.x + 10};
        int[] yPoints = {goal.y, goal.y + 12, goal.y + 24};

        g2.fillPolygon(xPoints, yPoints, 3);
    }

    private void drawControls(Graphics2D g2) {

        g2.setColor(Color.BLACK);
        g2.setFont(new Font("Arial", Font.BOLD, 13));

        g2.drawString(
                "Move: A/D or Arrow Keys   Jump: SPACE   Menu: ESC",
                270, 575
        );
    }

    // =====================================
    // MENU AND OVERLAYS
    // =====================================

    private void drawMenu(Graphics2D g2) {

        g2.setColor(new Color(0, 0, 0, 190));
        g2.fillRect(0, 0, WIDTH, HEIGHT);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 46));

        drawCentered(g2, "BALL ADVENTURE", 175);

        g2.setFont(new Font("Arial", Font.PLAIN, 19));
        drawCentered(g2, "Choose your game mode", 225);

        g2.setColor(new Color(30, 130, 230));
        g2.fillRoundRect(280, 280, 340, 65, 18, 18);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 25));
        drawCentered(g2, "JOURNEY MODE", 322);

        g2.setColor(new Color(220, 90, 35));
        g2.fillRoundRect(280, 365, 340, 65, 18, 18);

        g2.setColor(Color.WHITE);
        drawCentered(g2, "SURVIVAL MODE", 407);

        g2.setFont(new Font("Arial", Font.PLAIN, 15));

        drawCentered(g2, "Journey: Complete 20 platformer levels", 475);
        drawCentered(g2, "Survival: Endless runner - jump over obstacles", 505);
        drawCentered(g2, "Press 1 for Journey or 2 for Survival", 545);
    }

    private void drawOverlay(
            Graphics2D g2,
            String title,
            String subtitle
    ) {

        g2.setColor(new Color(0, 0, 0, 185));
        g2.fillRoundRect(100, 190, 700, 190, 25, 25);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 32));

        drawCentered(g2, title, 265);

        g2.setFont(new Font("Arial", Font.PLAIN, 19));
        drawCentered(g2, subtitle, 320);
    }

    private void drawCentered(Graphics2D g2, String text, int y) {

        FontMetrics fm = g2.getFontMetrics();

        int x = (WIDTH - fm.stringWidth(text)) / 2;

        g2.drawString(text, x, y);
    }

    // =====================================
    // GAME OBJECT CLASSES
    // =====================================

    private static class Platform {

        Rectangle bounds;

        Platform(int x, int y, int width, int height) {
            bounds = new Rectangle(x, y, width, height);
        }
    }

    private static class Coin {

        Rectangle bounds;

        Coin(int x, int y) {
            bounds = new Rectangle(x, y, 20, 20);
        }
    }

    private static class Spike {

        Rectangle bounds;

        Spike(int x, int y, int width, int height) {
            bounds = new Rectangle(x, y, width, height);
        }
    }

    private static class Enemy {

        Rectangle bounds;

        int minX;
        int maxX;
        int speed;

        Enemy(int x, int y, int maxX, int speed) {

            bounds = new Rectangle(x, y, 35, 35);

            this.minX = x;
            this.maxX = maxX;
            this.speed = speed;
        }

        void update() {

            bounds.x += speed;

            if (bounds.x <= minX
                    || bounds.x + bounds.width >= maxX) {

                speed = -speed;
            }
        }
    }

    private static class Obstacle {

        Rectangle bounds;
        boolean flying;

        Obstacle(int x, int y, int width, int height, boolean flying) {

            bounds = new Rectangle(x, y, width, height);
            this.flying = flying;
        }
    }

    private static class RunnerCoin {

        Rectangle bounds;

        RunnerCoin(int x, int y) {
            bounds = new Rectangle(x, y, 20, 20);
        }
    }
}
