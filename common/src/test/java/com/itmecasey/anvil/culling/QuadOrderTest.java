package com.itmecasey.anvil.culling;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class QuadOrderTest {
    @Test
    void sameOrderAsAStableSortByFloatCompare() {
        float[] odd = {0.0F, -0.0F, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.MIN_VALUE, -Float.MIN_VALUE, Float.MAX_VALUE, 1, 1, -1};
        Random random = new Random(5);
        for (int round = 0; round < 500; round++) {
            float[] distances = new float[random.nextInt(200)];
            for (int i = 0; i < distances.length; i++) {
                distances[i] = switch (random.nextInt(3)) {
                    case 0 -> odd[random.nextInt(odd.length)];
                    case 1 -> random.nextInt(9);
                    default -> random.nextFloat() * 300 - 100;
                };
            }
            int[] expected = IntStream.range(0, distances.length).boxed().sorted((a, b) -> Float.compare(distances[b], distances[a])).mapToInt(Integer::intValue).toArray();
            assertArrayEquals(expected, QuadOrder.farToNear(distances));
        }
    }
}
