package rescue.model;

import rescue.enums.AnimalType;
import rescue.enums.RescueSkill;
import rescue.enums.TeamStatus;
import rescue.exception.InvalidTeamException;
import rescue.exception.MissingEquipmentException;
import rescue.exception.TeamUnavailableException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RescueTeam {
    private final String teamId;
    private final List<TeamMember> members = new ArrayList<>();
    private final List<AnimalType> animalCategories;
    private final List<RescueSkill> skills;
    private final List<Equipment> equipment = new ArrayList<>();
    private final List<RescueIncident> activeIncidents = new ArrayList<>();
    private final int maxIncidents;
    private TeamStatus status;

    public RescueTeam(String teamId, List<AnimalType> animalCategories,
                      List<RescueSkill> skills, int maxIncidents) throws InvalidTeamException {
        if (teamId == null || teamId.isBlank()) {
            throw new InvalidTeamException("Team ID is empty");
        }
        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must handle at least one animal category");
        }
        if (skills == null) {
            throw new InvalidTeamException("Team " + teamId + " has no skills list");
        }
        if (maxIncidents < 1) {
            throw new InvalidTeamException("Team " + teamId + " must allow at least 1 incident");
        }
        this.teamId = teamId.trim();
        this.animalCategories = new ArrayList<>(animalCategories);
        this.skills = new ArrayList<>(skills);
        this.maxIncidents = maxIncidents;
        this.status = TeamStatus.AVAILABLE;
    }

    public void addMember(TeamMember member) { members.add(member); }
    public void addEquipment(Equipment item) { equipment.add(item); }

    public boolean canHandle(AnimalType type) {
        return animalCategories.contains(type);
    }

    public boolean hasSkills(List<RescueSkill> required) {
        return skills.containsAll(required);
    }

    public boolean hasEquipment(List<Equipment> required) {
        return equipment.containsAll(required);
    }

    public synchronized boolean isAvailable() {
        return status == TeamStatus.AVAILABLE && activeIncidents.size() < maxIncidents;
    }

    public synchronized int getCurrentWorkload() {
        return activeIncidents.size();
    }

    public synchronized void assignIncident(RescueIncident incident)
            throws TeamUnavailableException, MissingEquipmentException {
        if (!isAvailable()) {
            throw new TeamUnavailableException("Team " + teamId + " is not available (status "
                    + status + ", workload " + activeIncidents.size() + "/" + maxIncidents + ")");
        }
        if (!hasEquipment(incident.getRequiredEquipment())) {
            throw new MissingEquipmentException("Team " + teamId
                    + " lacks the equipment required for incident " + incident.getIncidentId());
        }
        activeIncidents.add(incident);
        refreshStatus();
    }

    public synchronized void releaseIncident(RescueIncident incident) {
        activeIncidents.remove(incident);
        refreshStatus();
    }

    private void refreshStatus() {
        if (status == TeamStatus.UNAVAILABLE) {
            return;
        }
        status = (activeIncidents.size() >= maxIncidents) ? TeamStatus.ASSIGNED : TeamStatus.AVAILABLE;
    }

    public String getTeamId() { return teamId; }
    public int getMaxIncidents() { return maxIncidents; }
    public synchronized TeamStatus getStatus() { return status; }
    public List<TeamMember> getMembers() { return Collections.unmodifiableList(members); }
    public List<AnimalType> getAnimalCategories() { return Collections.unmodifiableList(animalCategories); }
    public List<RescueSkill> getSkills() { return Collections.unmodifiableList(skills); }
    public List<Equipment> getEquipment() { return Collections.unmodifiableList(equipment); }

    public synchronized void setStatus(TeamStatus status) {
        this.status = status;
        refreshStatus();
    }

    public synchronized void restoreIncident(RescueIncident incident) {
        if (!activeIncidents.contains(incident)) {
            activeIncidents.add(incident);
            refreshStatus();
        }
    }
    @Override
    public String toString() {
        return teamId + " [" + status + ", workload " + getCurrentWorkload() + "/" + maxIncidents + "]";
    }
}