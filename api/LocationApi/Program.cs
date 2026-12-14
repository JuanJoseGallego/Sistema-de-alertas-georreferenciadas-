using Microsoft.EntityFrameworkCore;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.IdentityModel.Tokens;
using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using LocationApi.Data;
using LocationApi.Models;

var builder = WebApplication.CreateBuilder(args);

builder.Configuration.AddJsonFile(
    "secrets.json",
    optional: true,
    reloadOnChange: false
);
builder.Configuration.AddEnvironmentVariables();
builder.Configuration.AddCommandLine(args);


// ============================================================
// BASE DE DATOS
// ============================================================

var connectionString =
    builder.Configuration.GetConnectionString("DefaultConnection");

if (string.IsNullOrWhiteSpace(connectionString))
{
    throw new InvalidOperationException(
        "Connection string no configurada. Define ConnectionStrings:DefaultConnection en secrets.json o ConnectionStrings__DefaultConnection como variable de entorno."
    );
}

builder.Services.AddDbContext<AppDbContext>(options =>
    options.UseSqlServer(connectionString));


// ============================================================
// CONFIGURACIÓN JWT
// ============================================================

var jwtKey = builder.Configuration["Jwt:Key"]
    ?? throw new InvalidOperationException(
        "JWT Key no configurada"
    );

if (string.IsNullOrWhiteSpace(jwtKey))
{
    throw new InvalidOperationException("JWT Key no configurada");
}

var jwtIssuer = builder.Configuration["Jwt:Issuer"]
    ?? throw new InvalidOperationException(
        "JWT Issuer no configurado"
    );

var jwtAudience = builder.Configuration["Jwt:Audience"]
    ?? throw new InvalidOperationException(
        "JWT Audience no configurado"
    );

var jwtExpirationMinutes =
    int.Parse(
        builder.Configuration["Jwt:ExpirationMinutes"] ?? "60"
    );


// ============================================================
// AUTENTICACIÓN JWT
// ============================================================

builder.Services
    .AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(options =>
    {
        options.TokenValidationParameters =
            new TokenValidationParameters
            {
                ValidateIssuerSigningKey = true,

                IssuerSigningKey =
                    new SymmetricSecurityKey(
                        Encoding.UTF8.GetBytes(jwtKey)
                    ),

                ValidateIssuer = true,
                ValidIssuer = jwtIssuer,

                ValidateAudience = true,
                ValidAudience = jwtAudience,

                ValidateLifetime = true,

                ClockSkew = TimeSpan.Zero
            };
    });


// ============================================================
// AUTORIZACIÓN
// ============================================================

builder.Services.AddAuthorization();


// ============================================================
// CREAR APLICACIÓN
// ============================================================

var app = builder.Build();


// ============================================================
// MIDDLEWARE
// ============================================================

app.UseAuthentication();
app.UseAuthorization();


// ============================================================
// POST /api/auth/register
// REGISTRAR USUARIO
// ============================================================

app.MapPost("/api/auth/register", async (
    RegisterRequest request,
    AppDbContext db) =>
{
    if (string.IsNullOrWhiteSpace(request.Name) ||
        string.IsNullOrWhiteSpace(request.LastName) ||
        string.IsNullOrWhiteSpace(request.Cedula) ||
        string.IsNullOrWhiteSpace(request.Email) ||
        string.IsNullOrWhiteSpace(request.Phone) ||
        string.IsNullOrWhiteSpace(request.Password))
    {
        return Results.BadRequest(new
        {
            message = "Todos los campos son obligatorios"
        });
    }


    var name = request.Name.Trim();

    var lastName = request.LastName.Trim();

    var cedula = request.Cedula.Trim();

    var email = request.Email.Trim().ToLower();

    var phone = request.Phone.Trim();


    var existingUser = await db.Users
        .FirstOrDefaultAsync(
            u => u.Email == email ||
                 u.Cedula == cedula
        );


    if (existingUser != null)
    {
        if (existingUser.Email == email)
        {
            return Results.BadRequest(new
            {
                message = "El correo ya está registrado"
            });
        }

        if (existingUser.Cedula == cedula)
        {
            return Results.BadRequest(new
            {
                message = "La cédula ya está registrada"
            });
        }
    }


    var passwordHash =
        BCrypt.Net.BCrypt.HashPassword(
            request.Password
        );


    var user = new User
    {
        Name = name,

        LastName = lastName,

        Cedula = cedula,

        Email = email,

        Phone = phone,

        PasswordHash = passwordHash,

        // El registro público SIEMPRE crea ciudadanos
        Role = "Ciudadano",

        Active = true
    };


    db.Users.Add(user);

    await db.SaveChangesAsync();


    return Results.Ok(new
    {
        message = "Usuario registrado correctamente",

        user = new
        {
            user.Id,
            user.Name,
            user.LastName,
            user.Cedula,
            user.Email,
            user.Phone,
            user.Role,
            user.Active
        }
    });
});


// ============================================================
// POST /api/auth/login
// INICIAR SESIÓN
// ============================================================

app.MapPost("/api/auth/login", async (
    LoginRequest request,
    AppDbContext db) =>
{
    if (string.IsNullOrWhiteSpace(request.Email) ||
        string.IsNullOrWhiteSpace(request.Password))
    {
        return Results.BadRequest(new
        {
            message = "Correo y contraseña son obligatorios"
        });
    }


    var email = request.Email.Trim().ToLower();


    var user = await db.Users
        .FirstOrDefaultAsync(
            u => u.Email == email
        );


    if (user == null)
    {
        return Results.Unauthorized();
    }


    if (!user.Active)
    {
        return Results.Unauthorized();
    }


    var passwordValid =
        BCrypt.Net.BCrypt.Verify(
            request.Password,
            user.PasswordHash
        );


    if (!passwordValid)
    {
        return Results.Unauthorized();
    }


    // ========================================================
    // CLAIMS
    // ========================================================

    var claims = new[]
    {
        new Claim(
            JwtRegisteredClaimNames.Sub,
            user.Id.ToString()
        ),

        new Claim(
            ClaimTypes.NameIdentifier,
            user.Id.ToString()
        ),

        new Claim(
            JwtRegisteredClaimNames.Email,
            user.Email
        ),

        new Claim(
            ClaimTypes.Name,
            user.Name
        ),

        new Claim(
            ClaimTypes.Role,
            user.Role
        )
    };


    // ========================================================
    // LLAVE
    // ========================================================

    var key =
        new SymmetricSecurityKey(
            Encoding.UTF8.GetBytes(jwtKey)
        );


    var credentials =
        new SigningCredentials(
            key,
            SecurityAlgorithms.HmacSha256
        );


    // ========================================================
    // TOKEN
    // ========================================================

    var token =
        new JwtSecurityToken(
            issuer: jwtIssuer,

            audience: jwtAudience,

            claims: claims,

            expires:
                DateTime.UtcNow.AddMinutes(
                    jwtExpirationMinutes
                ),

            signingCredentials: credentials
        );


    var tokenString =
        new JwtSecurityTokenHandler()
            .WriteToken(token);


    return Results.Ok(new
    {
        message = "Inicio de sesión exitoso",

        token = tokenString,

        user = new
        {
            user.Id,
            user.Name,
            user.LastName,
            user.Cedula,
            user.Email,
            user.Phone,
            user.Role,
            user.Active
        }
    });
});


// ============================================================
// GET /api/auth/me
// COMPROBAR TOKEN
// ============================================================

app.MapGet("/api/auth/me", (
    ClaimsPrincipal user) =>
{
    var userId =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;

    var name =
        user.FindFirst(
            ClaimTypes.Name
        )?.Value;

    var email =
        user.FindFirst(
            JwtRegisteredClaimNames.Email
        )?.Value;

    var role =
        user.FindFirst(
            ClaimTypes.Role
        )?.Value;


    return Results.Ok(new
    {
        message = "Token válido",

        user = new
        {
            id = userId,
            name,
            email,
            role
        }
    });

}).RequireAuthorization();


// ============================================================
// POST /api/alerts
// CREAR ALERTA
// SOLO CIUDADANOS
//
// CREA LA ALERTA CON LOS DATOS PRINCIPALES:
// - Tipo de emergencia
// - Ubicación
//
// Los detalles adicionales se pueden enviar después.
// ============================================================

app.MapPost("/api/alerts", async (
    AlertCreateRequest request,
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    // --------------------------------------------------------
    // Verificar rol
    // --------------------------------------------------------

    if (!user.IsInRole("Ciudadano"))
    {
        return Results.Forbid();
    }


    // --------------------------------------------------------
    // Obtener ciudadano desde JWT
    // --------------------------------------------------------

    var userIdString =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;


    if (!int.TryParse(userIdString, out var citizenId))
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // Verificar ciudadano
    // --------------------------------------------------------

    var citizen = await db.Users
        .FirstOrDefaultAsync(
            u => u.Id == citizenId &&
                 u.Active &&
                 u.Role == "Ciudadano"
        );


    if (citizen == null)
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // Validar datos principales
    // --------------------------------------------------------

    if (string.IsNullOrWhiteSpace(request.EmergencyType))
    {
        return Results.BadRequest(new
        {
            message = "El tipo de emergencia es obligatorio"
        });
    }


    // --------------------------------------------------------
    // Crear alerta
    // --------------------------------------------------------

    var alert = new Alert
    {
        CitizenId = citizenId,

        EmergencyTypeId = request.EmergencyTypeId,

        EmergencyType = request.EmergencyType.Trim(),

        Latitude = request.Latitude,

        Longitude = request.Longitude,

        // Los datos opcionales comienzan en NULL
        Address = null,

        Injured = null,

        HappeningNow = null,

        AffectedPerson = null,

        AdditionalInformation = null,

        CreatedAt = DateTime.UtcNow,

        Status = "Pendiente"
    };


    db.Alerts.Add(alert);

    await db.SaveChangesAsync();


    // --------------------------------------------------------
    // Respuesta
    // --------------------------------------------------------

    return Results.Ok(new
    {
        message = "Alerta creada correctamente",

        alert = new
        {
            alert.Id,

            alert.EmergencyTypeId,

            alert.EmergencyType,

            alert.Latitude,

            alert.Longitude,

            alert.Address,

            alert.Injured,

            alert.HappeningNow,

            alert.AffectedPerson,

            alert.AdditionalInformation,

            alert.CreatedAt,

            alert.Status
        }
    });

}).RequireAuthorization();

// ============================================================
// PUT /api/alerts/{id}/details
// COMPLETAR DATOS OPCIONALES DE UNA ALERTA
// SOLO EL CIUDADANO PROPIETARIO
// ============================================================

app.MapPut("/api/alerts/{id:int}/details", async (
    int id,
    AlertDetailsRequest request,
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    // --------------------------------------------------------
    // Verificar rol
    // --------------------------------------------------------

    if (!user.IsInRole("Ciudadano"))
    {
        return Results.Forbid();
    }


    // --------------------------------------------------------
    // Obtener ciudadano desde JWT
    // --------------------------------------------------------

    var userIdString =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;


    if (!int.TryParse(userIdString, out var citizenId))
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // Buscar alerta
    // --------------------------------------------------------

    var alert = await db.Alerts
        .FirstOrDefaultAsync(
            a => a.Id == id
        );


    if (alert == null)
    {
        return Results.NotFound(new
        {
            message = "Alerta no encontrada"
        });
    }


    // --------------------------------------------------------
    // Verificar propietario
    // --------------------------------------------------------

    if (alert.CitizenId != citizenId)
    {
        return Results.Forbid();
    }


    // --------------------------------------------------------
    // Solo se pueden completar detalles mientras
    // la alerta siga pendiente
    // --------------------------------------------------------

    if (alert.Status != "Pendiente")
    {
        return Results.Conflict(new
        {
            message =
                "La alerta ya no puede ser modificada"
        });
    }


    // --------------------------------------------------------
    // Actualizar únicamente los datos opcionales
    // --------------------------------------------------------

    if (request.Address != null)
    {
        alert.Address = request.Address.Trim();
    }


    if (request.Injured.HasValue)
    {
        alert.Injured = request.Injured.Value;
    }


    if (request.HappeningNow.HasValue)
    {
        alert.HappeningNow = request.HappeningNow.Value;
    }


    if (request.AffectedPerson.HasValue)
    {
        alert.AffectedPerson =
            request.AffectedPerson.Value;
    }


    if (request.AdditionalInformation != null)
    {
        alert.AdditionalInformation =
            request.AdditionalInformation.Trim();
    }


    await db.SaveChangesAsync();


    // --------------------------------------------------------
    // Respuesta
    // --------------------------------------------------------

    return Results.Ok(new
    {
        message = "Datos de la alerta actualizados correctamente",

        alert = new
        {
            alert.Id,

            alert.EmergencyTypeId,

            alert.EmergencyType,

            alert.Latitude,

            alert.Longitude,

            alert.Address,

            alert.Injured,

            alert.HappeningNow,

            alert.AffectedPerson,

            alert.AdditionalInformation,

            alert.CreatedAt,

            alert.Status
        }
    });

}).RequireAuthorization();

// ============================================================
// GET /api/alerts/pending
// OBTENER ALERTAS PENDIENTES
// SOLO POLICÍAS
// ============================================================

app.MapGet("/api/alerts/pending", async (
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    // --------------------------------------------------------
    // Solo policías
    // --------------------------------------------------------

    if (!user.IsInRole("Policia"))
    {
        return Results.Forbid();
    }


    // --------------------------------------------------------
    // Buscar alertas pendientes
    // Las más antiguas primero
    // --------------------------------------------------------

    var alerts = await db.Alerts
        .AsNoTracking()
        .Include(a => a.Citizen)
        .Where(a => a.Status == "Pendiente")
        .OrderBy(a => a.CreatedAt)
        .Select(a => new
        {
            a.Id,

            citizen = new
            {
                id = a.CitizenId,
                name = a.Citizen!.Name,
                lastName = a.Citizen.LastName,
                phone = a.Citizen.Phone
            },

            a.EmergencyTypeId,
            a.EmergencyType,

            a.Latitude,
            a.Longitude,
            a.Address,

            a.Injured,
            a.HappeningNow,
            a.AffectedPerson,
            a.AdditionalInformation,

            a.CreatedAt,
            a.Status
        })
        .ToListAsync();


    return Results.Ok(alerts);

}).RequireAuthorization();


// ============================================================
// GET /api/alerts/mine
// ALERTAS CREADAS POR EL CIUDADANO
// ============================================================

app.MapGet("/api/alerts/mine", async (
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    if (!user.IsInRole("Ciudadano"))
    {
        return Results.Forbid();
    }


    var userIdString =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;


    if (!int.TryParse(userIdString, out var citizenId))
    {
        return Results.Unauthorized();
    }


    var alerts = await db.Alerts
        .AsNoTracking()
        .Where(a => a.CitizenId == citizenId)
        .OrderByDescending(a => a.CreatedAt)
        .Select(a => new
        {
            a.Id,

            a.EmergencyTypeId,
            a.EmergencyType,

            a.Latitude,
            a.Longitude,
            a.Address,

            a.Injured,
            a.HappeningNow,
            a.AffectedPerson,
            a.AdditionalInformation,

            a.CreatedAt,
            a.Status,

            a.AssignedPoliceId,
            a.AssignedAt,
            a.CompletedAt
        })
        .ToListAsync();


    return Results.Ok(alerts);

}).RequireAuthorization();


// ============================================================
// GET /api/alerts/{id}
// DETALLE DE UNA ALERTA
// ============================================================

app.MapGet("/api/alerts/{id:int}", async (
    int id,
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    var alert = await db.Alerts
        .AsNoTracking()
        .Include(a => a.Citizen)
        .Include(a => a.AssignedPolice)
        .FirstOrDefaultAsync(a => a.Id == id);


    if (alert == null)
    {
        return Results.NotFound(new
        {
            message = "Alerta no encontrada"
        });
    }


    // --------------------------------------------------------
    // CIUDADANO
    // Solo puede consultar sus propias alertas
    // --------------------------------------------------------

    if (user.IsInRole("Ciudadano"))
    {
        var userIdString =
            user.FindFirst(
                ClaimTypes.NameIdentifier
            )?.Value;


        if (!int.TryParse(userIdString, out var citizenId))
        {
            return Results.Unauthorized();
        }


        if (alert.CitizenId != citizenId)
        {
            return Results.Forbid();
        }
    }


    // --------------------------------------------------------
    // POLICÍA
    // Puede consultar la alerta
    // --------------------------------------------------------

    if (!user.IsInRole("Ciudadano") &&
        !user.IsInRole("Policia"))
    {
        return Results.Forbid();
    }


    return Results.Ok(new
    {
        alert.Id,

        citizen = new
        {
            id = alert.CitizenId,
            name = alert.Citizen?.Name,
            lastName = alert.Citizen?.LastName,
            phone = alert.Citizen?.Phone
        },

        police = alert.AssignedPolice == null
            ? null
            : new
            {
                id = alert.AssignedPoliceId,
                name = alert.AssignedPolice.Name,
                lastName = alert.AssignedPolice.LastName
            },

        alert.EmergencyTypeId,
        alert.EmergencyType,

        alert.Latitude,
        alert.Longitude,
        alert.Address,

        alert.Injured,
        alert.HappeningNow,
        alert.AffectedPerson,
        alert.AdditionalInformation,

        alert.CreatedAt,
        alert.Status,
        alert.AssignedAt,
        alert.CompletedAt
    });

}).RequireAuthorization();


// ============================================================
// PUT /api/alerts/{id}/attend
// TOMAR / ATENDER ALERTA
// SOLO POLICÍAS
// ============================================================

app.MapPut("/api/alerts/{id:int}/attend", async (
    int id,
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    // --------------------------------------------------------
    // Verificar rol
    // --------------------------------------------------------

    if (!user.IsInRole("Policia"))
    {
        return Results.Forbid();
    }


    // --------------------------------------------------------
    // Obtener policía desde JWT
    // --------------------------------------------------------

    var userIdString =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;


    if (!int.TryParse(userIdString, out var policeId))
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // Verificar policía
    // --------------------------------------------------------

    var policeExists = await db.Users
        .AnyAsync(
            u => u.Id == policeId &&
                 u.Active &&
                 u.Role == "Policia"
        );


    if (!policeExists)
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // ASIGNACIÓN ATÓMICA
    //
    // Solo puede tomarla si todavía está Pendiente.
    //
    // Esto evita que dos policías puedan tomar
    // simultáneamente la misma alerta.
    // --------------------------------------------------------

    var affectedRows = await db.Alerts
        .Where(a =>
            a.Id == id &&
            a.Status == "Pendiente" &&
            a.AssignedPoliceId == null
        )
        .ExecuteUpdateAsync(setters =>
            setters
                .SetProperty(
                    a => a.AssignedPoliceId,
                    policeId
                )
                .SetProperty(
                    a => a.AssignedAt,
                    DateTime.UtcNow
                )
                .SetProperty(
                    a => a.Status,
                    "EnAtencion"
                )
        );


    // --------------------------------------------------------
    // No se pudo asignar
    // --------------------------------------------------------

    if (affectedRows == 0)
    {
        var exists = await db.Alerts
            .AnyAsync(a => a.Id == id);


        if (!exists)
        {
            return Results.NotFound(new
            {
                message = "Alerta no encontrada"
            });
        }


        return Results.Conflict(new
        {
            message =
                "La alerta ya fue tomada por otro policía"
        });
    }


    // --------------------------------------------------------
    // Obtener alerta actualizada
    // --------------------------------------------------------

    var alert = await db.Alerts
        .AsNoTracking()
        .Include(a => a.Citizen)
        .FirstAsync(a => a.Id == id);


    return Results.Ok(new
    {
        message = "Alerta asignada correctamente",

        alert = new
        {
            alert.Id,

            citizen = new
            {
                id = alert.CitizenId,
                name = alert.Citizen?.Name,
                lastName = alert.Citizen?.LastName,
                phone = alert.Citizen?.Phone
            },

            alert.EmergencyTypeId,
            alert.EmergencyType,

            alert.Latitude,
            alert.Longitude,
            alert.Address,

            alert.Injured,
            alert.HappeningNow,
            alert.AffectedPerson,
            alert.AdditionalInformation,

            alert.CreatedAt,
            alert.Status,
            alert.AssignedPoliceId,
            alert.AssignedAt
        }
    });

}).RequireAuthorization();


// ============================================================
// PUT /api/alerts/{id}/complete
// FINALIZAR ALERTA
// SOLO EL POLICÍA ASIGNADO
// ============================================================

app.MapPut("/api/alerts/{id:int}/complete", async (
    int id,
    ClaimsPrincipal user,
    AppDbContext db) =>
{
    if (!user.IsInRole("Policia"))
    {
        return Results.Forbid();
    }


    var userIdString =
        user.FindFirst(
            ClaimTypes.NameIdentifier
        )?.Value;


    if (!int.TryParse(userIdString, out var policeId))
    {
        return Results.Unauthorized();
    }


    // --------------------------------------------------------
    // Solo el policía asignado puede finalizarla
    // --------------------------------------------------------

    var affectedRows = await db.Alerts
        .Where(a =>
            a.Id == id &&
            a.AssignedPoliceId == policeId &&
            a.Status == "EnAtencion"
        )
        .ExecuteUpdateAsync(setters =>
            setters
                .SetProperty(
                    a => a.Status,
                    "Atendida"
                )
                .SetProperty(
                    a => a.CompletedAt,
                    DateTime.UtcNow
                )
        );


    if (affectedRows == 0)
    {
        var alertExists = await db.Alerts
            .AnyAsync(a => a.Id == id);


        if (!alertExists)
        {
            return Results.NotFound(new
            {
                message = "Alerta no encontrada"
            });
        }


        return Results.Conflict(new
        {
            message =
                "La alerta no está asignada a este policía o ya fue atendida"
        });
    }


    return Results.Ok(new
    {
        message = "Alerta marcada como atendida"
    });

}).RequireAuthorization();


// ============================================================
// COMPATIBILIDAD TEMPORAL
// SISTEMA ANTIGUO DE ALERTAS
// ============================================================

double lat = 0;

double lng = 0;

int emergencyTypeId = 0;

string emergencyType = "";

string address = "";

bool injured = false;

bool happeningNow = false;

bool affectedPerson = false;

string additionalInformation = "";


// ============================================================
// CUADRANTES
// ============================================================


 // ============================================================
 // CUADRANTES
 // Almacenados en SQL Server mediante Entity Framework Core
 // ============================================================

// GET /api/quadrants
// Devuelve los cuadrantes en orden alfabético.
app.MapGet("/api/quadrants", async (AppDbContext db) =>
{
    var quadrants = await db.Quadrants
        .AsNoTracking()
        .OrderBy(q => q.Name)
        .Select(q => new QuadrantDto(
            q.Id,
            q.Name,
            q.Phone
        ))
        .ToListAsync();

    return Results.Ok(quadrants);
});

// POST /api/quadrants
// Crea un cuadrante y lo guarda permanentemente.
app.MapPost("/api/quadrants", async (
    QuadrantCreateRequest request,
    AppDbContext db) =>
{
    if (string.IsNullOrWhiteSpace(request.Name) ||
        string.IsNullOrWhiteSpace(request.Phone))
    {
        return Results.BadRequest(new
        {
            message = "El nombre y el teléfono son obligatorios."
        });
    }

    var name = request.Name.Trim();
    var phone = request.Phone.Trim();

    if (name.Length > 100 || phone.Length > 30)
    {
        return Results.BadRequest(new
        {
            message = "El nombre admite hasta 100 caracteres y el teléfono hasta 30."
        });
    }

    var quadrant = new Quadrant
    {
        Name = name,
        Phone = phone
    };

    db.Quadrants.Add(quadrant);
    await db.SaveChangesAsync();

    return Results.Created(
        $"/api/quadrants/{quadrant.Id}",
        new
        {
            message = "Cuadrante agregado correctamente.",
            quadrant = new QuadrantDto(
                quadrant.Id,
                quadrant.Name,
                quadrant.Phone
            )
        }
    );
});

// PUT /api/quadrants/{id}
// Actualiza un cuadrante existente.
app.MapPut("/api/quadrants/{id:int}", async (
    int id,
    QuadrantUpdateDto request,
    AppDbContext db) =>
{
    if (string.IsNullOrWhiteSpace(request.Name) ||
        string.IsNullOrWhiteSpace(request.Phone))
    {
        return Results.BadRequest(new
        {
            message = "El nombre y el teléfono son obligatorios."
        });
    }

    var name = request.Name.Trim();
    var phone = request.Phone.Trim();

    if (name.Length > 100 || phone.Length > 30)
    {
        return Results.BadRequest(new
        {
            message = "El nombre admite hasta 100 caracteres y el teléfono hasta 30."
        });
    }

    var quadrant = await db.Quadrants
        .FirstOrDefaultAsync(q => q.Id == id);

    if (quadrant == null)
    {
        return Results.NotFound(new
        {
            message = $"No existe un cuadrante con el ID {id}."
        });
    }

    quadrant.Name = name;
    quadrant.Phone = phone;

    await db.SaveChangesAsync();

    return Results.Ok(new
    {
        message = "Cuadrante actualizado correctamente.",
        quadrant = new QuadrantDto(
            quadrant.Id,
            quadrant.Name,
            quadrant.Phone
        )
    });
});

// ============================================================
// POST /api/location
// ANTIGUO SISTEMA
// SE MANTIENE TEMPORALMENTE
// ============================================================

app.MapPost("/api/location", (LocationDto loc) =>
{
    if (loc.Lat.HasValue)
        lat = loc.Lat.Value;

    if (loc.Lng.HasValue)
        lng = loc.Lng.Value;


    if (loc.EmergencyTypeId.HasValue)
        emergencyTypeId = loc.EmergencyTypeId.Value;

    if (!string.IsNullOrEmpty(loc.EmergencyType))
        emergencyType = loc.EmergencyType;


    if (loc.Address != null)
        address = loc.Address;

    if (loc.Injured.HasValue)
        injured = loc.Injured.Value;

    if (loc.HappeningNow.HasValue)
        happeningNow = loc.HappeningNow.Value;

    if (loc.AffectedPerson.HasValue)
        affectedPerson = loc.AffectedPerson.Value;

    if (loc.AdditionalInformation != null)
        additionalInformation =
            loc.AdditionalInformation;


    return Results.Ok(new
    {
        message = "Datos de alerta recibidos"
    });
});


// ============================================================
// GET /api/location
// ANTIGUO SISTEMA
// SE MANTIENE TEMPORALMENTE
// ============================================================

app.MapGet("/api/location", () =>
{
    return Results.Json(new
    {
        lat,

        lng,

        emergencyTypeId,

        emergencyType,

        address,

        injured,

        happeningNow,

        affectedPerson,

        additionalInformation
    });
});


// ============================================================
// EJECUTAR API
// ============================================================

app.Run();


// ============================================================
// MODELO ANTIGUO DE LOCATION
// ============================================================

record LocationDto(
    int? EmergencyTypeId,
    string? EmergencyType,
    double? Lat,
    double? Lng,
    string? Address,
    bool? Injured,
    bool? HappeningNow,
    bool? AffectedPerson,
    string? AdditionalInformation
);


// ============================================================
// MODELO CUADRANTE
// ============================================================

record QuadrantDto(
    int Id,
    string Name,
    string Phone
);


// ============================================================
// ACTUALIZAR CUADRANTE
// ============================================================

record QuadrantUpdateDto(
    string Name,
    string Phone
);


// ============================================================
// NUEVO MODELO PARA CREAR ALERTAS
// ============================================================

record AlertCreateRequest(
    int EmergencyTypeId,
    string EmergencyType,
    double Latitude,
    double Longitude
);
record AlertDetailsRequest(
    string? Address,
    bool? Injured,
    bool? HappeningNow,
    bool? AffectedPerson,
    string? AdditionalInformation
);


// ============================================================
// MODELOS EXISTENTES DE AUTENTICACIÓN
// ============================================================

record RegisterRequest(
    string Name,
    string LastName,
    string Cedula,
    string Email,
    string Phone,
    string Password
);


record LoginRequest(
    string Email,
    string Password
); 

record QuadrantCreateRequest(
    string Name,
    string Phone
);