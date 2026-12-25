package tn.esprit.artisans.notification.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.notification.dto.ModeleRequest;
import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.exception.ConflictException;
import tn.esprit.artisans.notification.exception.ResourceNotFoundException;
import tn.esprit.artisans.notification.repository.ModeleMessageRepository;

/**
 * Gestion des modèles de messages. Pas de suppression : un modèle se désactive,
 * ce qui garde l'historique des notifications cohérent.
 */
@Service
@Transactional
public class ModeleMessageServiceImpl implements IModeleMessageService {

    private final ModeleMessageRepository repository;

    public ModeleMessageServiceImpl(ModeleMessageRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModeleMessage> lister() {
        return repository.findAll(Sort.by("code"));
    }

    @Override
    @Transactional(readOnly = true)
    public ModeleMessage consulter(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Modèle introuvable : id=" + id));
    }

    @Override
    public ModeleMessage creer(ModeleRequest request) {
        if (repository.existsByCode(request.code())) {
            throw new ConflictException("Un modèle existe déjà pour le code " + request.code());
        }
        ModeleMessage modele = new ModeleMessage(request.code(), request.titreModele(), request.contenuModele());
        modele.setActif(request.actif() == null || request.actif());
        return repository.save(modele);
    }

    @Override
    public ModeleMessage modifier(Long id, ModeleRequest request) {
        ModeleMessage modele = consulter(id);
        if (repository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("Un autre modèle utilise déjà le code " + request.code());
        }
        modele.setCode(request.code());
        modele.setTitreModele(request.titreModele());
        modele.setContenuModele(request.contenuModele());
        if (request.actif() != null) {
            modele.setActif(request.actif());
        }
        return repository.saveAndFlush(modele);
    }

    @Override
    public ModeleMessage changerActivation(Long id, boolean actif) {
        ModeleMessage modele = consulter(id);
        modele.setActif(actif);
        return repository.saveAndFlush(modele);
    }
}
