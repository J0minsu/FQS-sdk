package com.f4.fqs.springSdk.response;

/**
 * 순번 조회 결과.
 * <ul>
 *   <li>{@code status}: {@link Status#WAITING} 이면 아직 줄에 있고, {@link Status#ADMITTED} 면 입장 처리됐어요.</li>
 *   <li>{@code rank}: 내 앞에 있는 사람 수 (0 이면 맨 앞).</li>
 *   <li>{@code pollAfterSeconds}: 서버가 권하는 다음 조회까지의 간격. 앞에 사람이 많을수록 길어요 (2/5/10초).</li>
 * </ul>
 */
public class QueueRank {

    public enum Status { WAITING, ADMITTED }

    private Status status;
    private long rank;
    private int pollAfterSeconds;

    public QueueRank() {
    }

    public QueueRank(Status status, long rank, int pollAfterSeconds) {
        this.status = status;
        this.rank = rank;
        this.pollAfterSeconds = pollAfterSeconds;
    }

    public Status getStatus() {
        return status;
    }

    public long getRank() {
        return rank;
    }

    public int getPollAfterSeconds() {
        return pollAfterSeconds;
    }

    public boolean isAdmitted() {
        return status == Status.ADMITTED;
    }

    @Override
    public String toString() {
        return "QueueRank{status=" + status + ", rank=" + rank + ", pollAfterSeconds=" + pollAfterSeconds + '}';
    }
}
