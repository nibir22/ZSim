package com.zsim.core.components;

import com.zsim.core.communication.DangerReport;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CommunicationComponent
        implements Component {

    public static final long REPORT_LIFETIME = 3600;

    private static final int MAX_REPORTS = 32;

    private final Map<Long, DangerReport> reports =
            new LinkedHashMap<>();

    private long nextCommunicationTime;

    private int warningsSent;
    private int warningsReceived;

    public boolean receive(DangerReport report) {

        DangerReport existing = reports.get(
                report.originalSourceId()
        );

        if (existing != null
                && existing.observedTime()
                        >= report.observedTime()
                && existing.credibility()
                        >= report.credibility()) {

            return false;
        }

        reports.put(
                report.originalSourceId(),
                report
        );

        while (reports.size() > MAX_REPORTS) {

            reports.remove(
                    reports.keySet().iterator().next()
            );
        }

        warningsReceived++;

        return true;
    }

    public void forgetExpired(long time) {

        reports.values().removeIf(report ->
                time - report.observedTime()
                        >= REPORT_LIFETIME
        );
    }

    public List<DangerReport> getReports() {

        return List.copyOf(reports.values());
    }

    public double getConfidence() {

        double disbelief = 1.0;

        for (DangerReport report : reports.values()) {

            disbelief *= 1.0 - Math.max(
                    0,
                    Math.min(1, report.credibility())
            );
        }

        return 1.0 - disbelief;
    }

    public long getNextCommunicationTime() {

        return nextCommunicationTime;
    }

    public void setNextCommunicationTime(long time) {

        nextCommunicationTime = time;
    }

    public void recordWarningSent() {

        warningsSent++;
    }

    public int getWarningsSent() {

        return warningsSent;
    }

    public int getWarningsReceived() {

        return warningsReceived;
    }
}
