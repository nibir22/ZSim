package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;

public final class ScavengingComponent
        implements Component {

    private Long targetBuildingId;
    private ResourceType resource;

    private long searchCompleteTime = -1;
    private long retryAfter;

    private int successfulSearches;
    private int failedSearches;

    public boolean isActive() {
        return targetBuildingId != null;
    }

    public Long getTargetBuildingId() {
        return targetBuildingId;
    }

    public ResourceType getResource() {
        return resource;
    }

    public long getSearchCompleteTime() {
        return searchCompleteTime;
    }

    public long getRetryAfter() {
        return retryAfter;
    }

    public int getSuccessfulSearches() {
        return successfulSearches;
    }

    public int getFailedSearches() {
        return failedSearches;
    }

    public void begin(
            long buildingId,
            ResourceType resource
    ) {

        targetBuildingId = buildingId;
        this.resource = resource;

        searchCompleteTime = -1;
    }

    public void beginSearch(long completionTime) {

        searchCompleteTime = completionTime;
    }

    public void finish(
            boolean success,
            long retryAfter
    ) {

        if (success) {
            successfulSearches++;
        } else {
            failedSearches++;
        }

        cancel();

        this.retryAfter = retryAfter;
    }

    public void defer(long retryAfter) {

        cancel();

        this.retryAfter = retryAfter;
    }

    public void cancel() {

        targetBuildingId = null;
        resource = null;
        searchCompleteTime = -1;
    }
}
