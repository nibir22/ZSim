package com.zsim.core.components;

import com.zsim.core.schedule.ActivityType;

public record ScheduleComponent(
        int sleepStart,
        int sleepEnd,
        int workStart,
        int workEnd
) implements Component {

    public ScheduleComponent {

        validateMinute(sleepStart);
        validateMinute(sleepEnd);

        if ((workStart == -1) != (workEnd == -1)) {
            throw new IllegalArgumentException(
                    "Both work times must be specified."
            );
        }

        if (workStart != -1) {
            validateMinute(workStart);
            validateMinute(workEnd);
        }

        if (sleepStart == sleepEnd) {
            throw new IllegalArgumentException(
                    "Sleep interval cannot be empty."
            );
        }

        if (workStart != -1 && workStart == workEnd) {
            throw new IllegalArgumentException(
                    "Work interval cannot be empty."
            );
        }
    }

    public boolean hasWorkSchedule() {
        return workStart >= 0;
    }

    public ActivityType getActivity(int minuteOfDay) {

        validateMinute(minuteOfDay);

        if (contains(minuteOfDay, sleepStart, sleepEnd)) {
            return ActivityType.SLEEPING;
        }

        if (hasWorkSchedule()
                && contains(minuteOfDay, workStart, workEnd)) {

            return ActivityType.WORKING;
        }

        int minutesSinceWake =
                Math.floorMod(minuteOfDay - sleepEnd, 1440);

        if (minutesSinceWake < 60) {
            return ActivityType.PREPARING;
        }

        return ActivityType.RECREATION;
    }

    private static boolean contains(
            int minute,
            int start,
            int end
    ) {

        if (start < end) {
            return minute >= start && minute < end;
        }

        // Support intervals crossing midnight.
        return minute >= start || minute < end;
    }

    private static void validateMinute(int minute) {

        if (minute < 0 || minute >= 1440) {
            throw new IllegalArgumentException(
                    "Minute must be between 0 and 1439."
            );
        }
    }
}
