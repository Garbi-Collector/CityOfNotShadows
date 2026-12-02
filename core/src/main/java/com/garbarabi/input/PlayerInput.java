package com.garbarabi.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.Vector2;

/** Traduce las teclas del teclado a acciones del juego (movimiento, Z, X, C). */
public final class PlayerInput {
    private static final int[] MOVE_KEYS = {Input.Keys.LEFT, Input.Keys.RIGHT, Input.Keys.DOWN, Input.Keys.UP};

    private final boolean[] ignored = new boolean[MOVE_KEYS.length];  // teclas de movimiento que se ignoran hasta soltarlas
    private final Vector2 movement = new Vector2();  // reutilizado para no crear objetos en cada frame

    /** Movimiento deseado este frame, normalizado para que las diagonales no sean más rápidas. */
    public Vector2 readMovement() {
        movement.set(0f, 0f);
        for (int i = 0; i < MOVE_KEYS.length; i++) {
            boolean pressed = Gdx.input.isKeyPressed(MOVE_KEYS[i]);
            if (!pressed) ignored[i] = false;  // al soltarla, la tecla vuelve a funcionar
            if (!pressed || ignored[i]) continue;
            switch (MOVE_KEYS[i]) {
                case Input.Keys.LEFT:  movement.x -= 1.5f; break;
                case Input.Keys.RIGHT: movement.x += 1.5f; break;
                case Input.Keys.DOWN:  movement.y -= 1.5f; break;
                default:               movement.y += 1.5f; break;
            }
        }
        return movement.nor();
    }

    /** Ignora las teclas de movimiento que están apretadas ahora, hasta que se suelten. Las teclas nuevas sí funcionan. */
    public void ignoreHeldMovement() {
        for (int i = 0; i < MOVE_KEYS.length; i++) {
            ignored[i] = Gdx.input.isKeyPressed(MOVE_KEYS[i]);
        }
    }

    /** Z: confirmar. Avanza o completa el diálogo. */
    public boolean isConfirmPressed() {
        return Gdx.input.isKeyJustPressed(Input.Keys.Z);
    }

    /** X: cancelar. Cierra el menú. */
    public boolean isCancelPressed() {
        return Gdx.input.isKeyJustPressed(Input.Keys.X);
    }

    /** X mantenida: acelera la escritura del diálogo. */
    public boolean isCancelHeld() {
        return Gdx.input.isKeyPressed(Input.Keys.X);
    }

    /** C: abre y cierra el menú del personaje. */
    public boolean isMenuPressed() {
        return Gdx.input.isKeyJustPressed(Input.Keys.C);
    }
}
