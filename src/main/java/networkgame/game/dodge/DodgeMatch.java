package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.PlayerInfo;

public final class DodgeMatch {
    public record Participant(int playerId, String name, int character, DodgeArena.Position position) {}

    private final List<Participant> participants;

    public DodgeMatch(List<PlayerInfo> lobbyPlayers) {
        List<PlayerInfo> playersAtStart = List.copyOf(lobbyPlayers);
        List<DodgeArena.Position> startingPositions = DodgeArena.startingPositionsFor(playersAtStart.size());
        requireUniquePlayerIds(playersAtStart);
        List<Participant> participantsWithStartingPositions = new ArrayList<>();

        for (int index = 0; index < playersAtStart.size(); index++) {
            PlayerInfo player = playersAtStart.get(index);
            participantsWithStartingPositions.add(
                    new Participant(player.id(), player.name(), player.character(), startingPositions.get(index)));
        }

        participants = List.copyOf(participantsWithStartingPositions);
    }

    private static void requireUniquePlayerIds(List<PlayerInfo> players) {
        if (hasDuplicatePlayerId(players)) {
            throw new IllegalArgumentException("경기 참가자의 플레이어 ID가 중복됩니다.");
        }
    }

    private static boolean hasDuplicatePlayerId(List<PlayerInfo> players) {
        return players.stream().map(PlayerInfo::id).distinct().count() != players.size();
    }

    public List<Participant> participants() {
        return participants;
    }
}
