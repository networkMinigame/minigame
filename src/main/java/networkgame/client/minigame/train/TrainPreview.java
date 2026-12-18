package networkgame.client.minigame.train;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.List;
import java.util.SplittableRandom;
import javax.swing.*;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.input.ArrowKeys;
import networkgame.client.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.lobby.view.assets.LobbyAssets;
import networkgame.client.minigame.train.model.TrainState;
import networkgame.client.minigame.train.view.CatSpriteLookup;
import networkgame.client.minigame.train.view.TrainView;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.client.view.FullScreenWindow;
import networkgame.client.view.QuitDialog;
import networkgame.game.train.TrainMatch;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 서버 없이 열차 경기 모델을 EDT 타이머로 돌려, 방향키로 1P를 걸어 보는 실행 진입점. */
public final class TrainPreview {

    private static final Logger log = LoggerFactory.getLogger(TrainPreview.class);
    private static final int FRAME_MILLIS = 16;
    private static final int FIRST_PLAYER_ID = 0;

    private TrainPreview() {}

    public static void main(String[] args) {
        // 파일 읽기는 EDT를 막지 않게 main 스레드에서 끝내고, 화면만 EDT로 넘긴다.
        TrainAssets trainAssets;
        LobbyAssets lobbyAssets;
        QuitDialogAssets quitDialogAssets;
        try {
            trainAssets = TrainAssets.load();
            lobbyAssets = LobbyAssetLoader.load();
            quitDialogAssets = QuitDialogAssets.load();
        } catch (IOException exception) {
            log.error("열차 에셋 읽기 실패", exception);
            return;
        }

        SwingUtilities.invokeLater(() -> showFullScreenWindow(trainAssets, lobbyAssets::sprite, quitDialogAssets));
    }

    private static void showFullScreenWindow(
            TrainAssets trainAssets, CatSpriteLookup catSprites, QuitDialogAssets quitDialogAssets) {
        FlatLightLaf.setup();
        JFrame window = new JFrame("열차 승객 세기");
        TrainMatch match = createPreviewMatch();
        TrainState trainState = new TrainState();
        trainState.start(match.startingPlayers());
        trainState.placePassengers(match.playerPassengers());
        ArrowKeys keys = new ArrowKeys(window);
        Timer frameTimer = new Timer(FRAME_MILLIS, null);
        Runnable onQuitRequested = () -> quitIfConfirmed(window, quitDialogAssets, frameTimer);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                onQuitRequested.run();
            }
        });
        TrainView view = new TrainView(
                trainAssets,
                catSprites,
                FIRST_PLAYER_ID,
                trainState::findAll,
                trainState::passengersOf,
                trainState::localCount);
        window.setContentPane(view);
        FullScreenWindow.coverScreen(window);
        FullScreenWindow.bindEscape(window, onQuitRequested);
        window.setVisible(true);
        advanceEachFrame(frameTimer, match, trainState, keys, view);
    }

    // 경기는 2명부터라 2P를 함께 넣는다. 2P는 입력이 없어 오른쪽 위 칸에 서 있기만 한다.
    private static TrainMatch createPreviewMatch() {
        List<PlayerInfo> players = List.of(
                new PlayerInfo(FIRST_PLAYER_ID, "1P", 0, 0, 0, Direction.DOWN),
                new PlayerInfo(FIRST_PLAYER_ID + 1, "2P", 1, 0, 0, Direction.DOWN));
        return new TrainMatch(players, new SplittableRandom());
    }

    // Timer는 EDT에서 돌아서 경기 모델과 화면 상태를 한 스레드만 다룬다. 밀리초 미만 나머지는 다음 프레임으로 넘긴다.
    private static void advanceEachFrame(
            Timer frameTimer, TrainMatch match, TrainState trainState, ArrowKeys keys, TrainView view) {
        long[] lastFrameNanos = {System.nanoTime()};
        frameTimer.addActionListener(event -> {
            long elapsedMillis = (System.nanoTime() - lastFrameNanos[0]) / 1_000_000;
            lastFrameNanos[0] += elapsedMillis * 1_000_000;
            match.setPressedDirections(FIRST_PLAYER_ID, keys.pressed());
            match.updateGame(elapsedMillis);
            trainState.moveAll(match.playerMoveStates());
            view.repaint();
        });
        frameTimer.start();
    }

    private static void quitIfConfirmed(JFrame window, QuitDialogAssets quitDialogAssets, Timer frameTimer) {
        if (playerChoseQuit(window, quitDialogAssets)) {
            frameTimer.stop();
            window.dispose();
        }
    }

    // 종료 확인 대화상자를 띄우고, 닫힐 때까지 기다렸다가 "종료"를 골랐는지 돌려준다.
    private static boolean playerChoseQuit(JFrame window, QuitDialogAssets quitDialogAssets) {
        return QuitDialog.confirm(window, quitDialogAssets);
    }
}
