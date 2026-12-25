package tn.esprit.catalogue.messaging;

import jakarta.persistence.*;

// Boite d'envoi : l'evenement est enregistre avec la modification, puis supprime une fois recu par le broker
@Entity
public class EvenementEnAttente {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String cle;

	@Column(nullable = false, length = 1_000_000)
	private String contenu;

	protected EvenementEnAttente() {
	}

	EvenementEnAttente(String cle, String contenu) {
		this.cle = cle;
		this.contenu = contenu;
	}

	String getCle() {
		return cle;
	}

	String getContenu() {
		return contenu;
	}
}
