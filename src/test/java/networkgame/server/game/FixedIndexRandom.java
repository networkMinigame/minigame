package networkgame.server.game;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/** 첫 순번 뽑기(경기 고르기)만 정한 순번을 돌려주고 받은 범위를 기록한다. 나머지 난수는 고정 시드로 만든다. */
public final class FixedIndexRandom implements RandomGenerator {
    private final int index;
    private final RandomGenerator seededRandomGenerator = new SplittableRandom(0);
    final List<Integer> requestedBounds = new ArrayList<>();
    private boolean indexPicked;

    FixedIndexRandom(int index) {
        this.index = index;
    }

    /** 후보는 MiniGameType 선언 순서라 순번 0이 돌진 피하기다. */
    public static FixedIndexRandom pickingDodge() {
        return new FixedIndexRandom(0);
    }

    public static FixedIndexRandom pickingTrain() {
        return new FixedIndexRandom(1);
    }

    @Override
    public int nextInt(int bound) {
        if (indexPicked) {
            return seededRandomGenerator.nextInt(bound);
        }
        indexPicked = true;
        requestedBounds.add(bound);
        return index;
    }

    @Override
    public long nextLong() {
        return seededRandomGenerator.nextLong();
    }
}
