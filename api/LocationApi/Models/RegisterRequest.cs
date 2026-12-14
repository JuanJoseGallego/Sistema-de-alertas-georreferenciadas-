namespace LocationApi.Models;

public class RegisterRequest
{
    public string Name { get; set; } = "";

    public string LastName { get; set; } = "";

    public string Cedula { get; set; } = "";

    public string Email { get; set; } = "";

    public string Phone { get; set; } = "";

    public string Password { get; set; } = "";
}