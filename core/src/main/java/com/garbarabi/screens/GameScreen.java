package com.garbarabi.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.garbarabi.Assets;
import com.garbarabi.CityOfNotShadowsGame;
import com.garbarabi.GameConfig;
import com.garbarabi.entities.Player;
import com.garbarabi.entities.PlayerProfile;
import com.garbarabi.i18n.Localization;
import com.garbarabi.input.PlayerInput;
import com.garbarabi.ui.DialogueBox;
import com.garbarabi.ui.IrisTransition;
import com.garbarabi.ui.PlayerMenu;
import com.garbarabi.world.CollisionSystem;
import com.garbarabi.world.GameMap;
import com.garbarabi.world.WorldObjects;

/** Pantalla principal: mapa, jugador, diálogo inicial y menú del personaje. */
public class GameScreen extends ScreenAdapter {
    private static final float MAX_DELTA = 1f / 30f; // evita saltos grandes tras pausas o arrastres de ventana

    private static final String START_SPAWN = "spawn_inicio_juego";
    private static final float INTERACT_REACH = 0.2f;  // tiles que "alcanza" el jugador hacia donde mira

    private final SpriteBatch batch;
    private final GameMap gameMap;
    private final CollisionSystem collisions;
    private final WorldObjects world;
    private final Localization text;
    private final Player player;
    private final PlayerInput input = new PlayerInput();
    private final OrthographicCamera camera = new OrthographicCamera();  // sigue al jugador, en unidades de tile
    private final FitViewport viewport;                                  // mantiene la proporción del mundo al cambiar el tamaño
    private final OrthographicCamera uiCamera = new OrthographicCamera();  // cámara fija para la interfaz
    private final FitViewport uiViewport;
    private final PlayerProfile profile = new PlayerProfile();
    private final DialogueBox dialogue;
    private final PlayerMenu menu;
    private final IrisTransition iris = new IrisTransition();
    private WorldObjects.Teleport pendingTeleport;  // teletransporte en curso mientras el iris se cierra
    private boolean intro = true;  // pantalla negra con el diálogo inicial; el mundo aparece al terminar
    private final Vector2 noMovement = new Vector2();  // movimiento nulo, usado mientras hay interfaz abierta

    public GameScreen(CityOfNotShadowsGame game) {
        this.batch = game.batch;

        TiledMap map = game.assets.getMap(Assets.MAP_TEST);
        this.gameMap = new GameMap(map, batch);
        float unitsPerPixel = 1f / gameMap.getTileSizePx();

        this.collisions = new CollisionSystem(map, unitsPerPixel);
        this.world = new WorldObjects(map, unitsPerPixel);
        this.text = game.text;
        Vector2 start = world.getSpawn(START_SPAWN);
        this.player = new Player(game.assets, 0f, 0f, unitsPerPixel);
        player.placeAt(start.x, start.y);

        // Viewport en unidades de tile: 320x240 px -> 20x15 tiles con tile de 16.
        float tile = gameMap.getTileSizePx();
        this.viewport = new FitViewport(GameConfig.VIRTUAL_WIDTH / tile, GameConfig.VIRTUAL_HEIGHT / tile, camera);

        // Interfaz en píxeles de sprite (escala UI_SCALE). Eje Y hacia arriba, el estándar de libGDX para fuentes.
        uiCamera.setToOrtho(false, GameConfig.UI_WIDTH, GameConfig.UI_HEIGHT);
        this.uiViewport = new FitViewport(GameConfig.UI_WIDTH, GameConfig.UI_HEIGHT, uiCamera);

        this.dialogue = new DialogueBox(game.assets.getMap(Assets.UI_BOX), game.font);
        this.menu = new PlayerMenu(game.assets.getMap(Assets.UI_BOX), game.assets, game.font, game.text, profile);
        dialogue.open(game.text.getArray("dialogue.intro"));  // el diálogo inicial se muestra al entrar
    }

    /** Un frame: procesa entrada, actualiza al jugador, dibuja el mapa y luego la interfaz encima. */
    @Override
    public void render(float delta) {
        float dt = Math.min(delta, MAX_DELTA);
        Vector2 movement = noMovement;
        iris.update(dt);
        if (iris.isFinished()) finishIrisPhase();

        // Mientras hay diálogo o menú abierto, el jugador no se mueve.
        if (iris.isActive()) {
            input.readMovement();  // solo para que se actualicen las teclas ignoradas; el jugador no se mueve
        } else if (dialogue.isActive()) {
            dialogue.update(dt, input);
            if (intro && !dialogue.isActive()) intro = false;  // fin del diálogo inicial: aparece el mundo
        } else if (menu.isOpen()) {
            menu.update(dt, input);
        } else if (input.isMenuPressed()) {
            menu.open();
        } else if (input.isConfirmPressed() && tryInteract()) {
            // el diálogo del objeto ya quedó abierto
        } else {
            movement = input.readMovement();
        }
        player.update(dt, movement, collisions, gameMap.getWidthTiles(), gameMap.getHeightTiles());

        WorldObjects.Teleport teleport = (intro || iris.isActive()) ? null : world.findTeleport(player.getHitbox());
        if (teleport != null) {
            pendingTeleport = teleport;
            if (teleport.stopPlayer) input.ignoreHeldMovement();
            iris.close();
        }

        // Cámara fija sobre el jugador. El seguimiento suave llega en la Fase 2.
        camera.position.set(player.getCenterX(), player.getCenterY(), 0f);

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        if (!intro) {
            viewport.apply();
            camera.update();
            gameMap.render(camera);

            batch.begin();
            player.draw(batch);
            batch.end();
        }

        // La interfaz se dibuja después, con su propia cámara, para que quede por encima del mapa.
        uiViewport.apply(true);
        batch.setProjectionMatrix(uiCamera.combined);
        batch.begin();
        menu.draw(batch);
        dialogue.draw(batch);
        iris.draw(batch);
        batch.end();
    }

    /** Fin de una fase del iris: al cerrarse se mueve al jugador y se abre; al abrirse se devuelve el control. */
    private void finishIrisPhase() {
        if (iris.getPhase() == IrisTransition.Phase.CLOSING) {
            player.placeAt(pendingTeleport.destination.x, pendingTeleport.destination.y);
            pendingTeleport = null;
            iris.open();
        } else {
            iris.reset();
        }
    }

    /** Si el jugador mira un objeto interactuable y lo toca, abre su diálogo. Devuelve true si lo hizo. */
    private boolean tryInteract() {
        WorldObjects.Interactable target = world.findInteractable(player.getInteractionArea(INTERACT_REACH));
        if (target == null) return false;
        String key = "interact." + target.name;
        String[] lines = text.getArray(key);
        dialogue.open(lines.length > 0 ? target.nextDialogue(lines) : new String[] {key});  // clave visible si falta el texto
        return true;
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height);
        uiViewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        iris.dispose();
        gameMap.dispose();
    }
}
