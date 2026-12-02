package com.garbarabi.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.utils.Disposable;
import com.garbarabi.GameConfig;

/**
 * Transición de iris pixelada: un círculo centrado en pantalla que se cierra (CLOSING) hasta dejarla negra
 * y luego se abre (OPENING). El círculo se arma con bloques de CELL píxeles de interfaz, para que sea pixelado.
 * Se dibuja en coordenadas de interfaz, encima de todo lo demás.
 */
public class IrisTransition implements Disposable {
    public enum Phase { IDLE, CLOSING, OPENING }

    private static final float DURATION = 0.35f;  // segundos que tarda en cerrarse o en abrirse
    private static final float CELL = 2f;         // lado de cada bloque, en píxeles de interfaz

    private final Texture pixel;
    private final float maxRadius;  // radio que cubre toda la pantalla
    private Phase phase = Phase.IDLE;
    private float time;

    public IrisTransition() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        pixel = new Texture(pixmap);
        pixmap.dispose();
        maxRadius = (float) Math.hypot(GameConfig.UI_WIDTH / 2f, GameConfig.UI_HEIGHT / 2f) + CELL;
    }

    /** Empieza a cerrar el iris (la pantalla se va a negro). */
    public void close() {
        phase = Phase.CLOSING;
        time = 0f;
    }

    /** Empieza a abrir el iris (la pantalla vuelve a verse). */
    public void open() {
        phase = Phase.OPENING;
        time = 0f;
    }

    /** Termina la transición y deja la pantalla libre. */
    public void reset() {
        phase = Phase.IDLE;
    }

    public Phase getPhase() {
        return phase;
    }

    public boolean isActive() {
        return phase != Phase.IDLE;
    }

    /** True cuando la fase actual (cerrar o abrir) ya llegó a su fin. */
    public boolean isFinished() {
        return phase != Phase.IDLE && time >= DURATION;
    }

    public void update(float delta) {
        if (phase != Phase.IDLE) time += delta;
    }

    public void draw(Batch batch) {
        if (phase == Phase.IDLE) return;
        float progress = Math.min(time / DURATION, 1f);
        float radius = maxRadius * (phase == Phase.CLOSING ? 1f - progress : progress);
        float centerX = GameConfig.UI_WIDTH / 2f;
        float centerY = GameConfig.UI_HEIGHT / 2f;
        float radiusSquared = radius * radius;

        batch.setColor(Color.BLACK);
        for (float y = 0f; y < GameConfig.UI_HEIGHT; y += CELL) {
            for (float x = 0f; x < GameConfig.UI_WIDTH; x += CELL) {
                float dx = x + CELL / 2f - centerX;
                float dy = y + CELL / 2f - centerY;
                if (dx * dx + dy * dy > radiusSquared) {
                    batch.draw(pixel, x, y, CELL, CELL);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        pixel.dispose();
    }
}
