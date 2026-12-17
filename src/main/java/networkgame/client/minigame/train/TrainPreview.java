package networkgame.client.minigame.train;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import javax.swing.*;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.minigame.train.view.TrainView;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.client.view.FullScreenWindow;
import networkgame.client.view.QuitDialog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 서버 없이 열차 승객 세기 첫 화면만 띄워 보는 실행 진입점. */
public final class TrainPreview {

    private static final Logger log = LoggerFactory.getLogger(TrainPreview.class);

    private TrainPreview() {}

    public static void main(String[] args) {
        // 파일 읽기는 EDT를 막지 않게 main 스레드에서 끝내고, 화면만 EDT로 넘긴다.
        TrainAssets trainAssets;
        QuitDialogAssets quitDialogAssets;
        try {
            trainAssets = TrainAssets.load();
            quitDialogAssets = QuitDialogAssets.load();
        } catch (IOException exception) {
            log.error("열차 에셋 읽기 실패", exception);
            return;
        }

        SwingUtilities.invokeLater(() -> showFullScreenWindow(trainAssets, quitDialogAssets));
    }

    private static void showFullScreenWindow(TrainAssets trainAssets, QuitDialogAssets quitDialogAssets) {
        FlatLightLaf.setup();
        JFrame window = new JFrame("열차 승객 세기");
        Runnable onQuitRequested = () -> quitIfConfirmed(window, quitDialogAssets);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                onQuitRequested.run();
            }
        });
        window.setContentPane(new TrainView(trainAssets, quitDialogAssets.quit(), onQuitRequested));
        FullScreenWindow.coverScreen(window);
        FullScreenWindow.bindEscape(window, onQuitRequested);
        window.setVisible(true);
    }

    private static void quitIfConfirmed(JFrame window, QuitDialogAssets quitDialogAssets) {
        if (playerChoseQuit(window, quitDialogAssets)) {
            window.dispose();
        }
    }

    // 종료 확인 대화상자를 띄우고, 닫힐 때까지 기다렸다가 "종료"를 골랐는지 돌려준다.
    private static boolean playerChoseQuit(JFrame window, QuitDialogAssets quitDialogAssets) {
        return QuitDialog.confirm(window, quitDialogAssets);
    }
}
