package networkgame.client.audio;

/** 메모리에 미리 불러 둔 소리 하나. 재생 메서드는 파일을 읽지 않는다. */
interface Sound extends AutoCloseable {

    /**
     * 아무 소리도 내지 않는 소리. 오디오 장치를 열 수 없을 때 대신 넣는다.
     *
     * <p>스피커가 없는 PC나 CI에서도 게임은 소리 없이 계속해야 하므로, 장치 오류로 시작을 막지 않는다. {@code null} 대신 이 객체를 넣어 호출부가 장치 유무를
     * 검사하지 않게 한다. 소리 파일이 없거나 깨진 경우는 리소스 설정 오류라서 이 객체로 넘기지 않고 예외를 던진다.
     */
    Sound SILENT = new Sound() {
        @Override
        public void playFromStart() {}

        @Override
        public int durationMillis() {
            return 0;
        }

        @Override
        public void loop() {}

        @Override
        public void stop() {}

        @Override
        public void rewind() {}

        @Override
        public void close() {}
    };

    /** 처음으로 돌아가 한 번 재생한다. 재생 중이면 끊고 다시 시작한다. */
    void playFromStart();

    int durationMillis();

    /** 지금 위치부터 끝없이 반복 재생한다. */
    void loop();

    /** 재생을 멈춘다. 위치는 그대로 둬서 {@link #loop()}로 이어서 재생할 수 있다. */
    void stop();

    void rewind();

    @Override
    void close();
}
