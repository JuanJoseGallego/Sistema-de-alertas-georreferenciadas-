namespace LocationApi.Models;

public class User
{
    public int Id { get; set; }

    public string Name { get; set; } = "";

    public string LastName { get; set; } = "";

    public string Cedula { get; set; } = "";

    public string Email { get; set; } = "";

    public string Phone { get; set; } = "";

    public string PasswordHash { get; set; } = "";

    public string Role { get; set; } = "Ciudadano";

    public bool Active { get; set; } = true;
}