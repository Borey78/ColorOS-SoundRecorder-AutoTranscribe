package io.github.borey.recorderautotranscribe;

/** Pagination and ordering rules for the recording status list. */
final class RecordingListPolicy {
    RecordingListPolicy() { }

    static int pageCount(int total, int pageSize) {
        if (pageSize <= 0) throw new IllegalArgumentException("pageSize must be positive");
        return Math.max(1, (Math.max(0, total) + pageSize - 1) / pageSize);
    }

    static int clampPage(int page, int total, int pageSize) {
        return Math.max(0, Math.min(page, pageCount(total, pageSize) - 1));
    }

    static int compare(boolean completeA, boolean summaryDoneA, boolean summarySkippedA, long dateA,
                       boolean completeB, boolean summaryDoneB, boolean summarySkippedB, long dateB) {
        int result = Boolean.compare(
                completeA && TaskPolicy.summarySatisfied(summaryDoneA, summarySkippedA),
                completeB && TaskPolicy.summarySatisfied(summaryDoneB, summarySkippedB));
        return result != 0 ? result : Long.compare(dateB, dateA);
    }
}
