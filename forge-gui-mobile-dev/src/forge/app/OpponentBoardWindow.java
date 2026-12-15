package forge.app;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Window;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * SpellTable-style pop-out for one opponent seat. Designed so later seats 2–3 can
 * each get a window; Phase 1 only opens seat 0 (the 1v1 foe). Shares GL context /
 * textures with the main {@link BattlefieldPrototype} window.
 */
public final class OpponentBoardWindow extends ApplicationAdapter {
    /** Reserved for up to 3 opponent windows in 4-player Commander. */
    public static final int MAX_OPPONENT_WINDOWS = 3;

    private final BattlefieldPrototype host;
    private final int seatIndex;
    private SpriteBatch batch;
    private ShapeRenderer shapes;
    private Lwjgl3Window window;
    private boolean closed;

    public OpponentBoardWindow(BattlefieldPrototype host, int seatIndex) {
        this.host = host;
        this.seatIndex = Math.max(0, Math.min(MAX_OPPONENT_WINDOWS - 1, seatIndex));
    }

    public int seatIndex() {
        return seatIndex;
    }

    public boolean isOpen() {
        return window != null && !closed;
    }

    public void open() {
        if (isOpen()) return;
        closed = false;
        Lwjgl3WindowConfiguration cfg = new Lwjgl3WindowConfiguration();
        cfg.setTitle(seatIndex == 0 ? "Battlefield — Opponent" : "Battlefield — Opponent " + (seatIndex + 1));
        cfg.setWindowedMode(1400, 788);
        cfg.setWindowPosition(80 + seatIndex * 40, 80 + seatIndex * 40);
        cfg.setDecorated(true);
        cfg.setResizable(true);
        cfg.setInitialBackgroundColor(com.badlogic.gdx.graphics.Color.BLACK);
        cfg.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override
            public boolean closeRequested() {
                close();
                return false;
            }
        });
        Lwjgl3Application app = (Lwjgl3Application) Gdx.app;
        window = app.newWindow(this, cfg);
    }

    public void close() {
        closed = true;
        if (window != null) {
            Lwjgl3Window closing = window;
            window = null;
            closing.closeWindow();
        }
        host.onOpponentWindowClosed(seatIndex);
    }

    @Override
    public void create() {
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return host.opponentWindowKey(keycode);
            }

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                return host.opponentWindowTouch(screenX, screenY, button, true);
            }

            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                return host.opponentWindowTouch(screenX, screenY, button, false);
            }

            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                return host.opponentWindowMove(screenX, screenY);
            }

            @Override
            public boolean mouseMoved(int screenX, int screenY) {
                return host.opponentWindowMove(screenX, screenY);
            }

            @Override
            public boolean scrolled(float amountX, float amountY) {
                return host.opponentWindowScroll(amountX, amountY);
            }
        });
    }

    @Override
    public void render() {
        if (closed || host == null) return;
        Gdx.gl.glClearColor(0.05f, 0.06f, 0.05f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        host.renderOpponentWindow(batch, shapes, seatIndex);
    }

    @Override
    public void dispose() {
        if (batch != null) batch.dispose();
        if (shapes != null) shapes.dispose();
        batch = null;
        shapes = null;
        window = null;
    }
}
