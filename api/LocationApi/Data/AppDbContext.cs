
using Microsoft.EntityFrameworkCore;
using LocationApi.Models;

namespace LocationApi.Data;

public class AppDbContext : DbContext
{
    public AppDbContext(DbContextOptions<AppDbContext> options)
        : base(options)
    {
    }

    public DbSet<User> Users => Set<User>();

    public DbSet<Alert> Alerts => Set<Alert>();

    public DbSet<Quadrant> Quadrants => Set<Quadrant>();

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        base.OnModelCreating(modelBuilder);

        // ========================================================
        // USERS
        // ========================================================

        modelBuilder.Entity<User>()
            .HasIndex(u => u.Email)
            .IsUnique();

        modelBuilder.Entity<User>()
            .HasIndex(u => u.Cedula)
            .IsUnique()
            .HasFilter("[Cedula] IS NOT NULL");

        // ========================================================
        // ALERTS
        // ========================================================

        modelBuilder.Entity<Alert>()
            .HasOne(a => a.Citizen)
            .WithMany()
            .HasForeignKey(a => a.CitizenId)
            .OnDelete(DeleteBehavior.Restrict);

        modelBuilder.Entity<Alert>()
            .HasOne(a => a.AssignedPolice)
            .WithMany()
            .HasForeignKey(a => a.AssignedPoliceId)
            .OnDelete(DeleteBehavior.Restrict);

        modelBuilder.Entity<Alert>()
            .Property(a => a.Status)
            .HasMaxLength(30);

        modelBuilder.Entity<Alert>()
            .Property(a => a.EmergencyType)
            .HasMaxLength(100);

        modelBuilder.Entity<Alert>()
            .Property(a => a.Address)
            .IsRequired(false)
            .HasMaxLength(300);

        modelBuilder.Entity<Alert>()
            .Property(a => a.Injured)
            .IsRequired(false);

        modelBuilder.Entity<Alert>()
            .Property(a => a.HappeningNow)
            .IsRequired(false);

        modelBuilder.Entity<Alert>()
            .Property(a => a.AffectedPerson)
            .IsRequired(false);

        modelBuilder.Entity<Alert>()
            .Property(a => a.AdditionalInformation)
            .IsRequired(false)
            .HasMaxLength(2000);

        // ========================================================
        // INDICES DE ALERTAS
        // ========================================================

        modelBuilder.Entity<Alert>()
            .HasIndex(a => a.Status);

        modelBuilder.Entity<Alert>()
            .HasIndex(a => a.CreatedAt);

        modelBuilder.Entity<Alert>()
            .HasIndex(a => a.CitizenId);

        modelBuilder.Entity<Alert>()
            .HasIndex(a => a.AssignedPoliceId);

        // ========================================================
        // QUADRANTS
        // ========================================================

        modelBuilder.Entity<Quadrant>(entity =>
        {
            entity.ToTable("Quadrants");

            entity.HasKey(q => q.Id);

            entity.Property(q => q.Name)
                .IsRequired()
                .HasMaxLength(100);

            entity.Property(q => q.Phone)
                .IsRequired()
                .HasMaxLength(30);
        });
    }
}
