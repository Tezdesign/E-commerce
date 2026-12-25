package tn.esprit.artisans.notification.service;

import java.util.List;

import tn.esprit.artisans.notification.dto.ModeleRequest;
import tn.esprit.artisans.notification.entity.ModeleMessage;

public interface IModeleMessageService {

    List<ModeleMessage> lister();

    ModeleMessage consulter(Long id);

    ModeleMessage creer(ModeleRequest request);

    ModeleMessage modifier(Long id, ModeleRequest request);

    ModeleMessage changerActivation(Long id, boolean actif);
}
