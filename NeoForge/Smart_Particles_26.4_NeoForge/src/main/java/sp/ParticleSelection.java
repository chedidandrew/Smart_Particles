package sp;

import java.util.BitSet;

/** Reusable bounded heap. Queue positions avoid retaining particles between ticks. */
public final class ParticleSelection {
    private double[] scores;
    private int[] positions;
    private BitSet marked;
    private int capacity, count, size, cursor, limit;
    private boolean selectDrops;

    public void trim(int limit) {
        if (scores != null && scores.length > Math.max(8192, limit * 4)) {
            scores = null;
            positions = null;
            marked = null;
        }
    }

    public void begin(int total, int limit) {
        this.limit = limit;
        selectDrops = total - limit < limit;
        capacity = Math.min(total - limit, limit);
        count = size = cursor = 0;
        trim(limit);
        if (scores == null || scores.length < capacity) {
            int length = Math.min(limit, Math.max(capacity, scores == null ? 16 : scores.length * 2));
            scores = new double[length];
            positions = new int[length];
        }
    }

    public void offer(double score) {
        int position = count++;
        // Negate for a min-heap of the worst particles. Prefer keeping earlier ties.
        double key = selectDrops ? -score : score;
        if (size < capacity) {
            scores[size] = key;
            positions[size++] = position;
            if (size == capacity) {
                for (int i = size / 2 - 1; i >= 0; i--) siftDown(i);
            }
        } else if (key < scores[0] || (selectDrops && key == scores[0])) {
            scores[0] = key;
            positions[0] = position;
            siftDown(0);
        }
    }

    public boolean finish() {
        if (count <= limit) return false;
        // Camera culling may already have removed some of the excess.
        if (selectDrops) {
            while (size > count - limit) {
                scores[0] = scores[--size];
                positions[0] = positions[size];
                siftDown(0);
            }
        }
        if (marked == null || marked.size() > Math.max(65536, count * 4)) {
            marked = new BitSet(count);
        } else {
            marked.clear();
        }
        for (int i = 0; i < size; i++) marked.set(positions[i]);
        return true;
    }

    public boolean dropNext() {
        return marked.get(cursor++) == selectDrops;
    }

    private boolean higher(int a, int b) {
        return scores[a] > scores[b] || (scores[a] == scores[b]
                && (selectDrops ? positions[a] < positions[b] : positions[a] > positions[b]));
    }

    private void siftDown(int parent) {
        for (int child = parent * 2 + 1; child < size; child = parent * 2 + 1) {
            if (child + 1 < size && higher(child + 1, child)) child++;
            if (!higher(child, parent)) break;
            double key = scores[parent];
            int position = positions[parent];
            scores[parent] = scores[child];
            positions[parent] = positions[child];
            scores[child] = key;
            positions[child] = position;
            parent = child;
        }
    }
}
