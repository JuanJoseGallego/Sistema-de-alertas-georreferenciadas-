namespace LocationApi.Models;

public class Alert
{
    public int Id { get; set; }

    public int CitizenId { get; set; }

    public int? AssignedPoliceId { get; set; }

    // DATOS PRINCIPALES
    public int EmergencyTypeId { get; set; }

    public string EmergencyType { get; set; } = "";

    public double Latitude { get; set; }

    public double Longitude { get; set; }


    // DATOS OPCIONALES
    public string? Address { get; set; }

    public bool? Injured { get; set; }

    public bool? HappeningNow { get; set; }

    public bool? AffectedPerson { get; set; }

    public string? AdditionalInformation { get; set; }


    // ESTADO DE LA ALERTA
    public DateTime CreatedAt { get; set; }

    public string Status { get; set; } = "Pendiente";

    public DateTime? AssignedAt { get; set; }

    public DateTime? CompletedAt { get; set; }


    // RELACIONES
    public User? Citizen { get; set; }

    public User? AssignedPolice { get; set; }
}