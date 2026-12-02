package com.garbarabi.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.garbarabi.GameConfig;

/**
 * Salida del juego manteniendo Esc: "EXIT" aparece en la esquina superior izquierda, de transparente a blanco,
 * y al verse completo el juego se cierra. Soltar Esc antes lo cancela.
 */
public class ExitPrompt {
    private static final String LABEL = "EXIT";
    private static final float HOLD_DURATION = 3f;  // segundos manteniendo Esc hasta que las letras se ven del todo
    private static final float FULL_DURATION = 0.2f;  // pausa en blanco antes de cerrar, para que llegue a verse
    private static final float MARGIN = 2f;  // separación con la esquina, en píxeles de interfaz

    private final BitmapFont font;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final FitViewport viewport = new FitViewport(GameConfig.UI_WIDTH, GameConfig.UI_HEIGHT, camera);
    private float held;  // segundos que lleva Esc apretado

    public ExitPrompt(BitmapFont font) {
        this.font = font;
    }

    public void update(float delta) {
        held = Gdx.input.isKeyPressed(Input.Keys.ESCAPE) ? held + delta : 0f;
        if (held >= HOLD_DURATION + FULL_DURATION) Gdx.app.exit();
    }

    /** Hay que llamarlo después de dibujar la pantalla, con el batch cerrado, para que quede por encima de todo. */
    public void draw(SpriteBatch batch) {
        if (held <= 0f) return;
        viewport.apply(true);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        float previousAlpha = font.getColor().a;  // la fuente es compartida: se restaura al terminar
        font.getColor().a = Math.min(held / HOLD_DURATION, 1f);
        PixelFont.drawAt(font, batch, LABEL, MARGIN, MARGIN);
        font.getColor().a = previousAlpha;
        batch.end();
    }

    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }
}
