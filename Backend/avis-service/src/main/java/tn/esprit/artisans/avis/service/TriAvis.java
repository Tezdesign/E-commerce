package tn.esprit.artisans.avis.service;

import org.springframework.data.domain.Sort;

/** Tris proposés par GET /api/avis (liste fermée : on n'expose pas les colonnes de la base). */
public enum TriAvis {

    RECENTS(Sort.by(Sort.Direction.DESC, "dateCreation", "id")),
    MEILLEURES_NOTES(Sort.by(Sort.Direction.DESC, "note", "dateCreation", "id")),
    MOINS_BONNES_NOTES(Sort.by(Sort.Order.asc("note"), Sort.Order.desc("dateCreation"), Sort.Order.desc("id")));

    private final Sort sort;

    TriAvis(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }
}
