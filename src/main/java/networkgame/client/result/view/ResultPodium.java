package networkgame.client.result.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import networkgame.client.result.model.ResultEntry;

/** 서버 순위를 유지하면서 단상에 놓을 순서와 높이를 정한다. */
final class ResultPodium {
    private ResultPodium() {}

    static List<ResultEntry> inDisplayOrder(List<ResultEntry> results) {
        List<ResultEntry> ordered = new ArrayList<>(results);
        ordered.sort(Comparator.comparingInt(ResultEntry::rank));
        if (ordered.size() > 1 && ordered.get(0).rank() == 1 && ordered.get(1).rank() > 1) {
            // 단독 1위가 있으면 바로 다음 참가자를 왼쪽에 놓는다. 공동 1위는 나란히 둔다.
            ordered.addFirst(ordered.remove(1));
        }
        return List.copyOf(ordered);
    }

    static int stepHeight(int rank) {
        return switch (rank) {
            case 1 -> 164;
            case 2 -> 130;
            case 3 -> 104;
            default -> 80;
        };
    }
}
