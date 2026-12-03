package com.zsim.core.components;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class FactionComponent implements Component {

    public enum AdmissionRule {
        MUTUAL_TRUST,
        SKILLS_OR_SUPPLIES,
        CLOSE_TIES
    }

    private final long id;
    private final AdmissionRule admissionRule;
    private final long shelterId;
    private final long formedAt;
    private final List<Long> members = new ArrayList<>();
    private final Set<Long> confirmedLosses = new HashSet<>();
    private final Map<Long, Integer> successfulTrades = new HashMap<>();
    private final Set<Long> allies = new TreeSet<>();
    private long leaderId;
    private long supplyRunnerId = -1;
    private long supplyRunnerLastAtShelter;

    public FactionComponent(long id, long shelterId, long formedAt, long leaderId, AdmissionRule admissionRule) {
        this.admissionRule = java.util.Objects.requireNonNull(admissionRule);
        this.id = id;
        this.shelterId = shelterId;
        this.formedAt = formedAt;
        this.leaderId = leaderId;
    }

    public AdmissionRule getAdmissionRule() {
        return admissionRule;
    }

    public boolean hasQuietPerimeter() {
        return admissionRule == AdmissionRule.CLOSE_TIES;
    }

    public long getId() {
        return id;
    }

    public long getShelterId() {
        return shelterId;
    }

    public long getFormedAt() {
        return formedAt;
    }

    public List<Long> getMembers() {
        return List.copyOf(members);
    }

    public int getMemberCount() {
        return members.size();
    }

    public List<Long> getActiveMembers() {
        return members.stream().filter(memberId -> !confirmedLosses.contains(memberId)).toList();
    }

    public int getActiveMemberCount() {
        return members.size() - confirmedLosses.size();
    }

    public boolean isActiveMember(long memberId) {
        return members.contains(memberId) && !confirmedLosses.contains(memberId);
    }

    public boolean confirmMemberDeath(long memberId) {
        return members.contains(memberId) && confirmedLosses.add(memberId);
    }

    public void addMember(long memberId) {
        if (!members.contains(memberId)) {
            members.add(memberId);
        }
    }

    public int recordTradeWith(long factionId) {
        return successfulTrades.merge(factionId, 1, Integer::sum);
    }

    public void allyWith(long factionId) {
        allies.add(factionId);
    }

    public void endAllianceWith(long factionId) {
        allies.remove(factionId);
        successfulTrades.remove(factionId);
    }

    public boolean isAlliedWith(long factionId) {
        return allies.contains(factionId);
    }

    public List<Long> getAllies() {
        return List.copyOf(allies);
    }

    public long getSupplyRunnerId() {
        return supplyRunnerId;
    }

    public long getSupplyRunnerLastAtShelter() {
        return supplyRunnerLastAtShelter;
    }

    public void assignSupplyRunner(long memberId, long time) {
        supplyRunnerId = memberId;
        supplyRunnerLastAtShelter = time;
    }

    public long getLeaderId() {
        return leaderId;
    }

    public void setLeaderId(long leaderId) {
        this.leaderId = leaderId;
    }
}
