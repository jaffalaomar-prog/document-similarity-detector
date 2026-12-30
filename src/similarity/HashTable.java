package similarity;

import java.util.ArrayList;
import java.util.List;

/**
 * Hash table with separate chaining and DJB2 hashing, written from scratch
 * (java.util.HashMap is deliberately not used).
 *
 * The bucket array doubles when the table is 75% full, which keeps chains
 * short and insert/get at O(1) on average.
 */
public class HashTable<V> {
    private static final double MAX_LOAD = 0.75;

    private static class Entry<V> {
        final String key;
        V value;

        Entry(String key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private List<List<Entry<V>>> buckets;
    private int size;

    public HashTable() {
        buckets = emptyBuckets(16);
    }

    /** DJB2: h = h * 33 + c for every character. */
    public static long djb2(String s) {
        long h = 5381;
        for (int i = 0; i < s.length(); i++) {
            h = ((h << 5) + h) + s.charAt(i);
        }
        return h;
    }

    /** Adds the key, or replaces its value if it is already present. */
    public void insert(String key, V value) {
        List<Entry<V>> bucket = bucketFor(key);
        for (Entry<V> entry : bucket) {
            if (entry.key.equals(key)) {
                entry.value = value;
                return;
            }
        }
        bucket.add(new Entry<>(key, value));
        size++;
        if (size > buckets.size() * MAX_LOAD) {
            grow();
        }
    }

    /** Returns the value for the key, or null if it is missing. */
    public V get(String key) {
        for (Entry<V> entry : bucketFor(key)) {
            if (entry.key.equals(key)) {
                return entry.value;
            }
        }
        return null;
    }

    public boolean contains(String key) {
        return get(key) != null;
    }

    public int size() {
        return size;
    }

    private List<Entry<V>> bucketFor(String key) {
        // floorMod, not abs: the hash can overflow to a negative number
        return buckets.get((int) Math.floorMod(djb2(key), (long) buckets.size()));
    }

    private void grow() {
        List<List<Entry<V>>> old = buckets;
        buckets = emptyBuckets(old.size() * 2);
        for (List<Entry<V>> bucket : old) {
            for (Entry<V> entry : bucket) {
                bucketFor(entry.key).add(entry);
            }
        }
    }

    private static <V> List<List<Entry<V>>> emptyBuckets(int count) {
        List<List<Entry<V>>> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(new ArrayList<>(2));
        }
        return result;
    }
}
