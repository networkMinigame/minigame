package networkgame.client.minigame.train.view;

import java.awt.*;
import javax.swing.*;

/** 열차 승객 세기 화면. 2x2로 나눠 왼쪽 위 칸에 1P 시점을 그리고, 나머지는 배경색으로 둡니다 */
public final class TrainView extends JPanel {

    public TrainView() {
        // PR #86 로딩 화면과 같은 색이라 넘어올 때 남는 영역 색이 바뀌지 않는다.
        setBackground(Color.BLACK);
    }
}
