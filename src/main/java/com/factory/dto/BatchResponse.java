package com.factory.dto;

import java.util.ArrayList;
import java.util.List;

public class BatchResponse {
    private int accepted;
    private int deduped;
    private int updated;
    private int rejected;
    private List<Rejection> rejections = new ArrayList<>();

    public BatchResponse() {
    }

    public int getAccepted() {
        return accepted;
    }

    public void setAccepted(int accepted) {
        this.accepted = accepted;
    }

    public int getDeduped() {
        return deduped;
    }

    public void setDeduped(int deduped) {
        this.deduped = deduped;
    }

    public int getUpdated() {
        return updated;
    }

    public void setUpdated(int updated) {
        this.updated = updated;
    }

    public int getRejected() {
        return rejected;
    }

    public void setRejected(int rejected) {
        this.rejected = rejected;
    }

    public List<Rejection> getRejections() {
        return rejections;
    }

    public void setRejections(List<Rejection> rejections) {
        this.rejections = rejections;
    }

    public void incrementAccepted() {
        this.accepted++;
    }

    public void incrementDeduped() {
        this.deduped++;
    }

    public void incrementUpdated() {
        this.updated++;
    }

    public void addRejection(Rejection rejection) {
        this.rejected++;
        this.rejections.add(rejection);
    }
}
