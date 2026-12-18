package networkgame.server;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/** 범위를 받는 순번 뽑기는 늘 같은 순번을 돌려주고 받은 범위를 기록한다. 나머지 난수는 고정 시드로 만든다. */
final class FixedIndexRandom implements RandomGenerator {
    private final int index;
    private final RandomGenerator seededRandom = new SplittableRandom(0);
    final List<Integer> requestedBounds = new ArrayList<>();

    FixedIndexRandom(int index) {
        this.index = index;
    }

    /** 후보 중 선언 순서가 첫 번째인 돌진 피하기를 고르는 경기 관리자. */
    static GameManager firstCandidateGameManager() {
        return new GameManager(new FixedIndexRandom(0));
    }

    @Override
    public int nextInt(int bound) {
        requestedBounds.add(bound);
        return index;
    }

    @Override
    public long nextLong() {
        return seededRandom.nextLong();
    }
}
