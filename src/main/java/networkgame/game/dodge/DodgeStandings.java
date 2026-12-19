package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import networkgame.protocol.GameStanding;
import networkgame.protocol.PlayerInfo;

/** 탈락 시각에 따라 돌진 피하기의 최종 순위를 매긴다. */
final class DodgeStandings {
    private DodgeStandings() {}

    /** 같은 시각의 탈락자는 공동 순위로 묶고 그 인원수만큼 다음 순위를 건너뛴다. */
    static List<GameStanding> calculate(
            List<PlayerInfo> startingPlayers, Map<Integer, Long> eliminationTimes, OptionalInt winnerId) {
        List<GameStanding> standings = new ArrayList<>(startingPlayers.size());
        List<PlayerInfo> eliminated = new ArrayList<>();
        for (PlayerInfo player : startingPlayers) {
            if (winnerId.isPresent() && player.id() == winnerId.getAsInt()) {
                standings.add(standingOf(player, 1));
            } else {
                eliminated.add(player);
            }
        }

        eliminated.sort(Comparator.comparingLong((PlayerInfo player) -> eliminationTimes.get(player.id()))
                .reversed());
        // 승자가 없으면 1위를 비워 둔다. 동순위에서는 시작 명단 순서를 유지한다.
        long previousTime = -1;
        int rank = 2;
        for (int index = 0; index < eliminated.size(); index++) {
            PlayerInfo player = eliminated.get(index);
            long time = eliminationTimes.get(player.id());
            if (time != previousTime) {
                rank = index + 2;
                previousTime = time;
            }
            standings.add(standingOf(player, rank));
        }
        return List.copyOf(standings);
    }

    private static GameStanding standingOf(PlayerInfo player, int rank) {
        return new GameStanding(player.id(), player.name(), player.character(), rank);
    }
}
