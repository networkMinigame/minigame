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
    private static final int WINNER_RANK = 1;
    private static final int FIRST_ELIMINATED_RANK = 2;

    private DodgeStandings() {}

    /** 같은 시각의 탈락자는 공동 순위로 묶고 그 인원수만큼 다음 순위를 건너뛴다. */
    static List<GameStanding> calculate(
            List<PlayerInfo> startingPlayers, Map<Integer, Long> eliminationTimes, OptionalInt winnerId) {
        List<GameStanding> standings = new ArrayList<>(startingPlayers.size());
        startingPlayers.stream()
                .filter(player -> isWinner(player, winnerId))
                .findFirst()
                .ifPresent(player -> standings.add(standingOf(player, WINNER_RANK)));
        List<EliminatedPlayer> eliminated = sortEliminatedPlayers(startingPlayers, eliminationTimes, winnerId);

        for (EliminatedPlayer player : eliminated) {
            standings.add(standingOf(player.playerInfo(), rankOf(player, eliminated)));
        }
        return List.copyOf(standings);
    }

    private static boolean isWinner(PlayerInfo player, OptionalInt winnerId) {
        return winnerId.isPresent() && player.id() == winnerId.getAsInt();
    }

    private static List<EliminatedPlayer> sortEliminatedPlayers(
            List<PlayerInfo> startingPlayers, Map<Integer, Long> eliminationTimes, OptionalInt winnerId) {
        return startingPlayers.stream()
                .filter(player -> !isWinner(player, winnerId))
                .map(player -> eliminatedPlayer(player, eliminationTimes))
                .sorted(Comparator.comparingLong(EliminatedPlayer::time).reversed())
                .toList();
    }

    private static EliminatedPlayer eliminatedPlayer(PlayerInfo player, Map<Integer, Long> eliminationTimes) {
        Long time = eliminationTimes.get(player.id());
        if (time == null) {
            throw new IllegalStateException("탈락 기록이 없는 참가자 ID " + player.id());
        }
        return new EliminatedPlayer(player, time);
    }

    // 우승자가 없으면 1위를 비운다. 같은 시각은 순위 계산에 포함하지 않는다.
    private static int rankOf(EliminatedPlayer player, List<EliminatedPlayer> eliminated) {
        return FIRST_ELIMINATED_RANK
                + (int) eliminated.stream()
                        .filter(other -> other.time() > player.time())
                        .count();
    }

    private static GameStanding standingOf(PlayerInfo player, int rank) {
        return new GameStanding(player.id(), player.name(), player.character(), rank);
    }

    private record EliminatedPlayer(PlayerInfo playerInfo, long time) {}
}
