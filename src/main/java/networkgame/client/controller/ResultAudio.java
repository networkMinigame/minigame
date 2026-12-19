package networkgame.client.controller;

import networkgame.client.audio.SoundPlayer;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

final class ResultAudio {
    private ResultAudio() {}

    static void play(SoundPlayer sounds, ServerMsg.GameResult result, Integer localPlayerId) {
        boolean won = localPlayerId != null
                && result.standings().stream()
                        .anyMatch(standing -> standing.playerId() == localPlayerId && standing.rank() == 1);
        if (result.gameType() == MiniGameType.DODGE && !won) {
            // 마지막 피격과 결과가 연달아 올 때 탈락음은 끝까지 들려준다.
            sounds.stopAllExcept(Effect.OUT);
            return;
        }
        sounds.stopAll();
        if (result.gameType() == MiniGameType.TRAIN) {
            if (won) sounds.playThen(Effect.TIME_UP, Effect.VICTORY);
            else sounds.play(Effect.TIME_UP);
        } else if (won) {
            sounds.play(Effect.VICTORY);
        }
    }
}
