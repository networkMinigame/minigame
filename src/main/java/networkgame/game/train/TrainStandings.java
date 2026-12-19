package networkgame.game.train;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import networkgame.game.train.TrainMatch.Participant;
import networkgame.protocol.GameStanding;

final class TrainStandings {
    private static final int FIRST_RANK = 1;
    private static final int DEFAULT_COUNT = 0;

    private TrainStandings() {}

    static List<GameStanding> calculate(
            List<Participant> participants, int passengerCount, Map<Integer, Integer> countsByPlayerId) {
        List<Answer> answers = answersByDifference(participants, passengerCount, countsByPlayerId);
        return answers.stream()
                .map(answer -> answer.toStanding(rankOf(answer, answers)))
                .toList();
    }

    private static List<Answer> answersByDifference(
            List<Participant> participants, int passengerCount, Map<Integer, Integer> countsByPlayerId) {
        return participants.stream()
                .map(player -> answerOf(player, passengerCount, countsByPlayerId))
                .sorted(Comparator.comparingInt(Answer::difference))
                .toList();
    }

    private static Answer answerOf(Participant player, int passengerCount, Map<Integer, Integer> countsByPlayerId) {
        int count = countsByPlayerId.getOrDefault(player.playerId(), DEFAULT_COUNT);
        int difference = Math.abs(count - passengerCount);
        return new Answer(player, difference);
    }

    private static int rankOf(Answer answer, List<Answer> answers) {
        long closerPlayers = answers.stream()
                .filter(other -> other.difference() < answer.difference())
                .count();
        return FIRST_RANK + Math.toIntExact(closerPlayers);
    }

    private record Answer(Participant participant, int difference) {
        GameStanding toStanding(int rank) {
            return new GameStanding(participant.playerId(), participant.name(), participant.character(), rank);
        }
    }
}
