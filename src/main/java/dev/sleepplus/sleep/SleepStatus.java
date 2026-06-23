package dev.sleepplus.sleep;

import java.util.List;
import org.bukkit.entity.Player;

public record SleepStatus(
        String worldName,
        boolean enabled,
        boolean sleepWindow,
        boolean night,
        boolean weatherSleep,
        int eligible,
        int sleeping,
        int required,
        int percentage,
        List<Player> eligiblePlayers,
        List<Player> sleepingPlayers,
        String inactiveReason
) {
    public SleepStatus {
        eligiblePlayers = List.copyOf(eligiblePlayers);
        sleepingPlayers = List.copyOf(sleepingPlayers);
    }

    public boolean active() {
        return enabled && sleepWindow && required > 0;
    }

    public boolean thresholdMet() {
        return active() && sleeping >= required;
    }

    public int progressPercent() {
        if (required <= 0) {
            return 0;
        }
        return (int) Math.min(100, Math.round((sleeping / (double) required) * 100.0D));
    }
}
