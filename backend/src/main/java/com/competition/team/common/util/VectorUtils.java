package com.competition.team.common.util;

/**
 * 向量工具:embedding 的 JSON 序列化与余弦相似度计算。
 * 未配置大模型时不会产生向量,这里只做纯本地计算。
 */
public final class VectorUtils {

    private VectorUtils() {
    }

    public static String toJson(float[] vector) {
        if (vector == null || vector.length == 0) {
            return null;
        }
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(vector[i]);
        }
        return builder.append(']').toString();
    }

    public static float[] fromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        String text = json.trim();
        if (!text.startsWith("[") || !text.endsWith("]")) {
            return null;
        }
        text = text.substring(1, text.length() - 1).trim();
        if (text.isEmpty()) {
            return null;
        }
        String[] parts = text.split(",");
        float[] vector = new float[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                vector[i] = Float.parseFloat(parts[i].trim());
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return vector;
    }

    /** 余弦相似度,维度不一致或零向量时返回 0 */
    public static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0;
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
