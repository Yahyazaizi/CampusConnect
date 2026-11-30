package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AdminParser {
    private AdminParser() {}

    @Nullable
    private static Long num(@Nullable Object v) {
        if (v instanceof Long) return (Long) v;
        if (v instanceof Integer) return ((Integer) v).longValue();
        if (v instanceof Double) return (long) ((Double) v).doubleValue();
        if (v instanceof Float) return (long) ((Float) v).floatValue();
        return null;
    }

    private static Set<String> names(Map<?, ?> map, String key) {
        Set<String> out = new LinkedHashSet<>();
        Object raw = map.get(key);
        if (raw instanceof List) for (Object o : (List<?>) raw) out.add(String.valueOf(o));
        return out;
    }

    public static Dashboard dashboard(@Nullable Object raw) {
        if (!(raw instanceof Map)) throw new IllegalArgumentException("Réponse invalide");
        Map<?, ?> map = (Map<?, ?>) raw;
        Object statsRaw = map.get("stats");
        Map<String, Map<String, Long>> sections = new LinkedHashMap<>();
        if (statsRaw instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) statsRaw).entrySet()) {
                Map<String, Long> inner = null;
                if (e.getValue() instanceof Map) {
                    inner = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> x : ((Map<?, ?>) e.getValue()).entrySet()) {
                        Long n = num(x.getValue());
                        if (n != null) inner.put(String.valueOf(x.getKey()), n);
                    }
                }
                sections.put(String.valueOf(e.getKey()), inner);
            }
        }
        return new Dashboard(num(map.get("generatedAt")), sections, names(map, "partial"), names(map, "unavailable"));
    }

    public static String format(@Nullable Long v) {
        return v != null ? v.toString() : "—";
    }

    public static String percent(@Nullable Double rate) {
        return rate != null ? Math.round(rate * 100) + " %" : "—";
    }
}
