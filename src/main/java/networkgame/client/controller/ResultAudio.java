package networkgame.client.controller;

import networkgame.client.audio.SoundPlayer;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

final class ResultAudio {

    private ResultAudio() {}

    static void onGameResult(SoundPlayer sounds, ServerMsg.GameResult result, Integer localPlayerId) {
        boolean localPlayerWon = isLocalPlayerWinner(result, localPlayerId);
        stopGameplaySounds(sounds, result.gameType(), localPlayerWon);
        playResultEffects(sounds, result.gameType(), localPlayerWon);
    }

    private static boolean isLocalPlayerWinner(ServerMsg.GameResult result, Integer localPlayerId) {
        return localPlayerId != null
                && result.standings().stream()
                        .anyMatch(standing -> standing.playerId() == localPlayerId && standing.rank() == 1);
    }

    private static void stopGameplaySounds(SoundPlayer sounds, MiniGameType gameType, boolean localPlayerWon) {
        if (shouldPreserveEliminationSound(gameType, localPlayerWon)) {
            // 마지막 피격과 결과가 연달아 올 때 탈락음은 끝까지 들려준다.
            sounds.stopAllExcept(Effect.OUT);
            return;
        }
        sounds.stopAll();
    }

    private static boolean shouldPreserveEliminationSound(MiniGameType gameType, boolean localPlayerWon) {
        return gameType == MiniGameType.DODGE && !localPlayerWon;
    }

    private static void playResultEffects(SoundPlayer sounds, MiniGameType gameType, boolean localPlayerWon) {
        if (gameType == MiniGameType.TRAIN) {
            playTrainResultEffects(sounds, localPlayerWon);
        } else if (localPlayerWon) {
            sounds.play(Effect.VICTORY);
        }
    }

    private static void playTrainResultEffects(SoundPlayer sounds, boolean localPlayerWon) {
        if (localPlayerWon) {
            sounds.playThen(Effect.TIME_UP, Effect.VICTORY);
        } else {
            sounds.play(Effect.TIME_UP);
        }
    }
}
