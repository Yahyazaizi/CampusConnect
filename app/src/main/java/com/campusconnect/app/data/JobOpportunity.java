package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Offre d'emploi ou de stage pour les étudiants EMSI (collection jobs). */
public final class JobOpportunity {
    @DocumentId private String id;
    private String title;
    private String company;
    private String companyLogoUrl;
    private String location;
    private String contractType;
    private String category;
    private Timestamp postedAt;
    private String description;
    private List<String> requirements;
    private List<String> skills;
    private String salary;
    private boolean isFeatured;
    private boolean isBookmarked;
    private boolean isApplied;

    public JobOpportunity() {
        this.id = "";
        this.title = "";
        this.company = "";
        this.companyLogoUrl = "";
        this.location = "";
        this.contractType = ContractType.STAGE_PFE.getLabel();
        this.category = JobCategory.INFORMATIQUE.getLabel();
        this.postedAt = Timestamp.now();
        this.description = "";
        this.requirements = Collections.emptyList();
        this.skills = Collections.emptyList();
        this.salary = "";
        this.isFeatured = false;
        this.isBookmarked = false;
        this.isApplied = false;
    }

    public JobOpportunity(String id, String title, String company, String companyLogoUrl, String location, String contractType, String category, Timestamp postedAt, String description, List<String> requirements, List<String> skills, String salary, boolean isFeatured, boolean isBookmarked, boolean isApplied) {
        this.id = id;
        this.title = title;
        this.company = company;
        this.companyLogoUrl = companyLogoUrl;
        this.location = location;
        this.contractType = contractType;
        this.category = category;
        this.postedAt = postedAt;
        this.description = description;
        this.requirements = requirements;
        this.skills = skills;
        this.salary = salary;
        this.isFeatured = isFeatured;
        this.isBookmarked = isBookmarked;
        this.isApplied = isApplied;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getCompanyLogoUrl() { return companyLogoUrl; }
    public void setCompanyLogoUrl(String companyLogoUrl) { this.companyLogoUrl = companyLogoUrl; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Timestamp getPostedAt() { return postedAt; }
    public void setPostedAt(Timestamp postedAt) { this.postedAt = postedAt; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<String> getRequirements() { return requirements; }
    public void setRequirements(List<String> requirements) { this.requirements = requirements; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }
    public String getSalary() { return salary; }
    public void setSalary(String salary) { this.salary = salary; }
    public boolean isFeatured() { return isFeatured; }
    public void setFeatured(boolean isFeatured) { this.isFeatured = isFeatured; }
    public boolean isBookmarked() { return isBookmarked; }
    public void setBookmarked(boolean isBookmarked) { this.isBookmarked = isBookmarked; }
    public boolean isApplied() { return isApplied; }
    public void setApplied(boolean isApplied) { this.isApplied = isApplied; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        JobOpportunity that = (JobOpportunity) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(company, that.company) && Objects.equals(companyLogoUrl, that.companyLogoUrl) && Objects.equals(location, that.location) && Objects.equals(contractType, that.contractType) && Objects.equals(category, that.category) && Objects.equals(postedAt, that.postedAt) && Objects.equals(description, that.description) && Objects.equals(requirements, that.requirements) && Objects.equals(skills, that.skills) && Objects.equals(salary, that.salary) && Objects.equals(isFeatured, that.isFeatured) && Objects.equals(isBookmarked, that.isBookmarked) && Objects.equals(isApplied, that.isApplied);
    }

    @Override public int hashCode() { return Objects.hash(id, title, company, companyLogoUrl, location, contractType, category, postedAt, description, requirements, skills, salary, isFeatured, isBookmarked, isApplied); }

    @Override public String toString() {
        return "JobOpportunity(" + "id=" + id + ", " + "title=" + title + ", " + "company=" + company + ", " + "companyLogoUrl=" + companyLogoUrl + ", " + "location=" + location + ", " + "contractType=" + contractType + ", " + "category=" + category + ", " + "postedAt=" + postedAt + ", " + "description=" + description + ", " + "requirements=" + requirements + ", " + "skills=" + skills + ", " + "salary=" + salary + ", " + "isFeatured=" + isFeatured + ", " + "isBookmarked=" + isBookmarked + ", " + "isApplied=" + isApplied + ")";
    }
}
