package com.togsyn.tech.dto;

import java.time.LocalDateTime;
import java.util.List;

public class UserDetailsDTO {
    private Long id;
    private String fullname;
    private String email;
    private List<String> role;
    private String gender;
    private String phone;
    private Integer experience;
    private String qualification;
    private String subject;
    private String description;
    private Double budgetAmount;
    private String budgetType;
    private String userId;
    //private boolean active;
    private String currency;
    private String profilePhoto;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;
    private AddressDTO address;
    private UserSkillDTO userSkill;
    private List<UserSubskillDTO> userSubskills;
    private WalletDTO wallet;
    private long viewsReceived;
    private long viewsMade;
    private  String mode;



    public long getViewsReceived() {
        return viewsReceived;
    }

    public void setViewsReceived(long viewsReceived) {
        this.viewsReceived = viewsReceived;
    }

    public long getViewsMade() {
        return viewsMade;
    }

    public void setViewsMade(long viewsMade) {
        this.viewsMade = viewsMade;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullname() {
        return fullname;
    }

    public void setFullname(String fullname) {
        this.fullname = fullname;
    }

    public String getEmail() {
        return email;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public List<String> getRole() {
        return role;
    }

    public void setRole(List<String> role) {
        this.role = role;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Integer getExperience() {
        return experience;
    }

    public void setExperience(Integer experience) {
        this.experience = experience;
    }

    public String getQualification() {
        return qualification;
    }

    public void setQualification(String qualification) {
        this.qualification = qualification;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Double getBudgetAmount() {
        return budgetAmount;
    }

    public void setBudgetAmount(Double budgetAmount) {
        this.budgetAmount = budgetAmount;
    }

    public String getBudgetType() {
        return budgetType;
    }

    public void setBudgetType(String budgetType) {
        this.budgetType = budgetType;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    /*public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }*/

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public LocalDateTime getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(LocalDateTime updatedDate) {
        this.updatedDate = updatedDate;
    }

    public AddressDTO getAddress() {
        return address;
    }

    public void setAddress(AddressDTO address) {
        this.address = address;
    }

    public UserSkillDTO getUserSkill() {
        return userSkill;
    }

    public void setUserSkill(UserSkillDTO userSkill) {
        this.userSkill = userSkill;
    }

    public List<UserSubskillDTO> getUserSubskills() {
        return userSubskills;
    }

    public void setUserSubskills(List<UserSubskillDTO> userSubskills) {
        this.userSubskills = userSubskills;
    }

    public WalletDTO getWallet() {
        return wallet;
    }

    public void setWallet(WalletDTO wallet) {
        this.wallet = wallet;
    }

    // Getters & Setters

    public String getProfilePhoto() {
        return profilePhoto;
    }

    public void setProfilePhoto(String profilePhoto) {
        this.profilePhoto = profilePhoto;
    }
}
