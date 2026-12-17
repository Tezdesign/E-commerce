package tn.esprit.catalogue.categorie;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
public class Categorie {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	private Long id;

	@NotBlank
	@Size(max = 100)
	@Column(nullable = false, unique = true, length = 100)
	private String nom;

	@Size(max = 255)
	private String description;

	public Long getId() { return id; }
	public String getNom() { return nom; }
	public void setNom(String nom) { this.nom = nom; }
	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
}
