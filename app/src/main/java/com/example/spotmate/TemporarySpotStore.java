package com.example.spotmate;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

// UI 테스트 전용: DB에 접근하지 않고 앱 프로세스의 메모리에 저장
public final class TemporarySpotStore {
    private static final List<Spot> spots = new ArrayList<>();
    private static final Set<String> reactions = new HashSet<>();
    private static long nextId = 1;

    public static long add(Spot spot) {
        spot.id = nextId++;
        spots.add(spot);
        return spot.id;
    }
    public static List<Spot> active() {
        List<Spot> result = new ArrayList<>();
        for (Spot spot : spots) {
            if (spot.getRemainingMillis() > 0) result.add(spot);
        }
        return result;
    }
    public static Spot getSpot(long id) {
        for (Spot spot : active()) if (spot.id == id) return spot;
        return null;
    }
    public static boolean hasReaction(long id, String type) {
        return reactions.contains(id + ":" + type);
    }
    public static boolean toggleReaction(long id, String type) {
        String key = id + ":" + type;
        if (reactions.remove(key)) return false;
        reactions.add(key);
        return true;
    }
}
