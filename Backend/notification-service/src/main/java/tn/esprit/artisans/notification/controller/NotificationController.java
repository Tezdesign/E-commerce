package tn.esprit.artisans.notification.controller;

import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.artisans.notification.dto.NotificationResponse;
import tn.esprit.artisans.notification.dto.PageResponse;
import tn.esprit.artisans.notification.dto.PreferencesDto;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.service.INotificationService;

/**
 * API des notifications. L'utilisateur est identifié par le "sub" de son jeton Keycloak :
 * il n'envoie jamais son identifiant lui-même, il ne peut donc lire que ses notifications.
 */
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Consultation et lecture des notifications")
public class NotificationController {

    private final INotificationService service;

    public NotificationController(INotificationService service) {
        this.service = service;
    }

    @GetMapping("/me")
    @Operation(summary = "Lister mes notifications (filtre facultatif lue=true|false)")
    public PageResponse<NotificationResponse> mesNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Boolean lue,
            @PageableDefault(size = 20, sort = "dateCreation", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.mesNotifications(jwt.getSubject(), lue, pageable), NotificationResponse::from);
    }

    @GetMapping("/me/non-lues/count")
    @Operation(summary = "Nombre de notifications non lues (badge de la cloche)")
    public Map<String, Long> compterNonLues(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("nonLues", service.compterNonLues(jwt.getSubject()));
    }

    @PatchMapping("/me/lire-tout")
    @Operation(summary = "Marquer toutes mes notifications comme lues")
    public Map<String, Integer> lireTout(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("misesAJour", service.marquerToutesLues(jwt.getSubject()));
    }

    @GetMapping("/me/preferences")
    @Operation(summary = "Mes préférences (suggestions de produits acceptées ou non)")
    public PreferencesDto preferences(@AuthenticationPrincipal Jwt jwt) {
        return new PreferencesDto(service.suggestionsAcceptees(jwt.getSubject()));
    }

    @PutMapping("/me/preferences")
    @Operation(summary = "Accepter ou refuser les suggestions de produits")
    public PreferencesDto changerPreferences(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody PreferencesDto preferences) {
        service.choisirSuggestions(jwt.getSubject(), preferences.suggestions());
        return preferences;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une notification (la sienne, ou n'importe laquelle pour l'admin)")
    public NotificationResponse consulter(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                          Authentication authentication) {
        return NotificationResponse.from(service.consulter(id, jwt.getSubject(), estAdmin(authentication)));
    }

    @PatchMapping("/{id}/lire")
    @Operation(summary = "Marquer ma notification comme lue")
    public NotificationResponse lire(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return NotificationResponse.from(service.marquerLue(id, jwt.getSubject()));
    }

    // ---------------- Administration ----------------

    @GetMapping
    @Operation(summary = "[admin] Rechercher les notifications (ex. statut=ECHEC)")
    public PageResponse<NotificationResponse> rechercher(
            @RequestParam(required = false) StatutNotification statut,
            @RequestParam(required = false) String destinataireId,
            @PageableDefault(size = 20, sort = "dateCreation", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.rechercher(statut, destinataireId, pageable), NotificationResponse::from);
    }

    @PostMapping("/{id}/relancer")
    @Operation(summary = "[admin] Regénérer une notification en échec")
    public NotificationResponse relancer(@PathVariable Long id) {
        return NotificationResponse.from(service.relancer(id));
    }

    private boolean estAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_admin".equals(a.getAuthority()));
    }
}
