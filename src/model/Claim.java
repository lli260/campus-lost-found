package model;

import java.time.LocalDateTime;

/** 认领申请，对应表 claim */
public class Claim {
    private int id;
    private int itemId;
    private String itemTitle;       // 连表查询
    private String itemType;        // 连表查询
    private int claimantId;
    private String claimantName;    // 连表查询
    private String contact;
    private String proof;
    private String status;          // PENDING/APPROVED/REJECTED
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getItemId() { return itemId; }
    public void setItemId(int itemId) { this.itemId = itemId; }
    public String getItemTitle() { return itemTitle; }
    public void setItemTitle(String itemTitle) { this.itemTitle = itemTitle; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public int getClaimantId() { return claimantId; }
    public void setClaimantId(int claimantId) { this.claimantId = claimantId; }
    public String getClaimantName() { return claimantName; }
    public void setClaimantName(String claimantName) { this.claimantName = claimantName; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getProof() { return proof; }
    public void setProof(String proof) { this.proof = proof; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
}
