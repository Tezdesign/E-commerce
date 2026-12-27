package tn.esprit.artisans.avis.service;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.avis.config.RabbitMQConfig;
import tn.esprit.artisans.avis.dto.NoteArtisanResponse;
import tn.esprit.artisans.avis.dto.NoteProduitResponse;
import tn.esprit.artisans.avis.dto.NoteResponse;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.EvenementSortant;
import tn.esprit.artisans.avis.entity.Note;
import tn.esprit.artisans.avis.entity.ProduitReference;
import tn.esprit.artisans.avis.event.AvisPublie;
import tn.esprit.artisans.avis.exception.ResourceNotFoundException;
import tn.esprit.artisans.avis.repository.AvisRepository;
import tn.esprit.artisans.avis.repository.EvenementSortantRepository;
import tn.esprit.artisans.avis.repository.NoteRepository;
import tn.esprit.artisans.avis.repository.ProduitReferenceRepository;
import tools.jackson.databind.ObjectMapper;

@Service
public class NoteServiceImpl implements INoteService {

    private final NoteRepository noteRepository;
    private final AvisRepository avisRepository;
    private final ProduitReferenceRepository produitRepository;
    private final EvenementSortantRepository evenementRepository;
    private final ObjectMapper mapper;

    public NoteServiceImpl(NoteRepository noteRepository, AvisRepository avisRepository,
                           ProduitReferenceRepository produitRepository,
                           EvenementSortantRepository evenementRepository, ObjectMapper mapper) {
        this.noteRepository = noteRepository;
        this.avisRepository = avisRepository;
        this.produitRepository = produitRepository;
        this.evenementRepository = evenementRepository;
        this.mapper = mapper;
    }

    @Override
    public void creerSiAbsente(Long produitId) {
        if (!noteRepository.existsByProduitId(produitId)) {
            try {
                noteRepository.saveAndFlush(new Note(produitId));
            } catch (DataIntegrityViolationException dejaCreee) {
                // un autre client vient de publier le premier avis du produit : la ligne existe, c'est le but
            }
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recalculer(Avis avis, boolean nouvelAvis) {
        Long produitId = avis.getProduitId();
        Note note = noteRepository.findPourCalcul(produitId)
                .orElseThrow(() -> new IllegalStateException("Note absente pour le produit " + produitId));
        Double ancienneMoyenne = note.getMoyenne();
        long ancienNombre = note.getNombreAvis();

        AvisRepository.Statistiques s = avisRepository.statistiquesProduit(produitId);
        note.mettreAJour(s.getMoyenne(), s.getNombre());

        boolean inchangee = Objects.equals(ancienneMoyenne, note.getMoyenne()) && ancienNombre == note.getNombreAvis();
        if (nouvelAvis || !inchangee) {
            String artisanId = produitRepository.findById(produitId).map(ProduitReference::getArtisanId).orElse(null);
            AvisPublie evenement = new AvisPublie(UUID.randomUUID().toString(), Instant.now(), produitId,
                    note.getMoyenne(), note.getNombreAvis(), nouvelAvis, avis.getId(), avis.getNote(), artisanId);
            evenementRepository.save(new EvenementSortant(RabbitMQConfig.CLE_AVIS_PUBLIE,
                    mapper.writeValueAsString(evenement)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public NoteResponse noteProduit(Long produitId) {
        ProduitReference produit = produitRepository.findById(produitId).orElse(null);
        Note note = noteRepository.findByProduitId(produitId).orElse(null);
        if ((produit == null && note == null) || (produit != null && !produit.isActif())) {
            throw new ResourceNotFoundException("Produit introuvable : id=" + produitId);
        }
        Map<Integer, Long> repartition = new TreeMap<>(Map.of(1, 0L, 2, 0L, 3, 0L, 4, 0L, 5, 0L));
        avisRepository.repartition(produitId).forEach(r -> repartition.put(r.getNote(), r.getNombre()));
        return new NoteResponse(produitId, produit == null ? null : produit.getNom(),
                note == null ? null : note.getMoyenne(), note == null ? 0 : note.getNombreAvis(), repartition);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NoteProduitResponse> notesDesProduits(String artisanId, int page, int size) {
        return produitRepository.notesDesProduits(artisanId, PageRequest.of(page, size));
    }

    @Override
    @Transactional(readOnly = true)
    public NoteArtisanResponse noteArtisan(String artisanId) {
        AvisRepository.Statistiques s = avisRepository.statistiquesArtisan(artisanId);
        Double moyenne = s.getMoyenne() == null ? null : Math.round(s.getMoyenne() * 100) / 100.0;
        return new NoteArtisanResponse(artisanId, moyenne, s.getNombre());
    }
}
