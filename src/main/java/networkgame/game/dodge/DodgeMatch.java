package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import networkgame.protocol.PlayerInfo;

public final class DodgeMatch {
    public record Participant(int playerId, String name, int character, DodgeArena.Position position) {}

    private final List<Participant> participants;

    public DodgeMatch(List<PlayerInfo> lobbyPlayers) {
        List<PlayerInfo> playersAtStart = List.copyOf(lobbyPlayers);
        List<DodgeArena.Position> startingPositions = DodgeArena.startingPositionsFor(playersAtStart.size());
        Set<Integer> assignedPlayerIds = new HashSet<>();
        List<Participant> participantsWithStartingPositions = new ArrayList<>();

        for (int index = 0; index < playersAtStart.size(); index++) {
            PlayerInfo player = playersAtStart.get(index);
            if (!assignedPlayerIds.add(player.id())) {
                throw new IllegalArgumentException("경기 참가자의 플레이어 ID가 중복됩니다.");
            }
            participantsWithStartingPositions.add(
                    new Participant(player.id(), player.name(), player.character(), startingPositions.get(index)));
        }

        participants = List.copyOf(participantsWithStartingPositions);
    }

    public List<Participant> participants() {
        return participants;
    }
}
