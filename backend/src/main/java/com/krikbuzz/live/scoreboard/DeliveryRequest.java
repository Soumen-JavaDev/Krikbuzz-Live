package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;

public record DeliveryRequest(
        int runs,
        int extras,
        ExtraType extraType,
        boolean wicket,
        DismissalType dismissalType,
        String batterName,
        String bowlerName
) {
    public DeliveryRequest(
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            DismissalType dismissalType
    ) {
        this(runs, extras, extraType, wicket, dismissalType, null, null);
    }
}
