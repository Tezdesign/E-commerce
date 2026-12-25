import { Facture, LIBELLES_METHODE, Transaction } from './models';

/**
 * Facture PDF mise en page, generee dans le navigateur (jsPDF) a partir des donnees
 * de GET /factures/{id} et GET /paiements/{id}. Le PDF du serveur (/factures/{id}/pdf) reste inchange.
 */

type RGB = [number, number, number];
const BLEU: RGB = [15, 58, 90];
const VERT: RGB = [38, 185, 154];
const TERRE: RGB = [194, 85, 58];
const GRIS: RGB = [110, 122, 134];
const GRIS_CLAIR: RGB = [243, 245, 248];
const TEXTE: RGB = [20, 32, 43];

const tnd = (n: number) =>
  new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 3, maximumFractionDigits: 3 })
    .format(Number(n))
    // jsPDF (polices standard) n'affiche pas l'espace insecable fine utilise par fr-FR
    .replace(/[\u202f\u00a0]/g, ' ');

const date = (iso: string, heure = false) =>
  new Date(iso).toLocaleDateString('fr-FR', {
    day: '2-digit',
    month: 'long',
    year: 'numeric',
    ...(heure ? { hour: '2-digit', minute: '2-digit' } : {}),
  });

export async function genererFacturePdf(f: Facture, t: Transaction | null): Promise<void> {
  const { jsPDF, GState } = await import('jspdf');
  const doc = new jsPDF({ unit: 'mm', format: 'a4' });
  const L = 210;
  const marge = 18;

  // ---------- Bandeau d'en-tete ----------
  doc.setFillColor(...BLEU);
  doc.rect(0, 0, L, 46, 'F');
  // motif losange discret (transparent) a droite du bandeau
  doc.saveGraphicsState();
  doc.setGState(new GState({ opacity: 0.1, 'stroke-opacity': 0.1 }));
  doc.setDrawColor(255, 255, 255);
  doc.setLineWidth(0.25);
  for (let x = 110; x < L + 20; x += 12) {
    for (let y = -6; y < 52; y += 12) {
      doc.lines([[6, 6], [-6, 6], [-6, -6], [6, -6]], x, y, [1, 1], 'S', true);
    }
  }
  doc.restoreGraphicsState();

  // logo
  doc.setFillColor(...VERT);
  doc.circle(marge + 7, 20, 7, 'F');
  doc.setFillColor(255, 255, 255);
  doc.lines([[3.4, 3.4], [-3.4, 3.4], [-3.4, -3.4], [3.4, -3.4]], marge + 7, 16.6, [1, 1], 'F', true);

  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(18);
  doc.text('TuniCraft', marge + 18, 19);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9);
  doc.setTextColor(180, 205, 225);
  doc.text("Plateforme de vente de produits artisanaux tunisiens", marge + 18, 25);

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(24);
  doc.setTextColor(255, 255, 255);
  doc.text('FACTURE', L - marge, 21, { align: 'right' });
  doc.setFontSize(10.5);
  doc.setTextColor(...VERT);
  doc.text(f.numero, L - marge, 29, { align: 'right' });

  // bande d'accent
  doc.setFillColor(...TERRE);
  doc.rect(0, 46, L, 1.6, 'F');

  // ---------- Infos facture ----------
  let y = 62;
  const bloc = (titre: string, lignes: string[], x: number) => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8);
    doc.setTextColor(...GRIS);
    doc.text(titre.toUpperCase(), x, y);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    doc.setTextColor(...TEXTE);
    lignes.forEach((l, i) => {
      if (i === 0) doc.setFont('helvetica', 'bold');
      doc.text(l, x, y + 6 + i * 5.2);
      if (i === 0) doc.setFont('helvetica', 'normal');
    });
  };
  bloc('Émetteur', ['TuniCraft SARL', 'Microservice Paiement', 'Tunis, Tunisie', 'paiement@tunicraft.tn'], marge);
  bloc('Facturé à', [`Client ${f.clientId}`, `Commande ${f.commandeId}`, `Transaction n° ${f.transactionId}`], 82);
  bloc('Détails', [
    `Émise le ${date(f.dateEmission)}`,
    t ? `Moyen : ${LIBELLES_METHODE[t.methode]}` : 'Paiement en ligne',
    t?.referenceExterne ? `Réf. : ${t.referenceExterne}` : '',
  ].filter(Boolean), 146);

  // ---------- Tableau ----------
  y = 100;
  const cols = [marge, 112, 140, 166];
  doc.setFillColor(...BLEU);
  doc.roundedRect(marge, y, L - 2 * marge, 10, 1.5, 1.5, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(8.5);
  doc.setTextColor(255, 255, 255);
  doc.text('DÉSIGNATION', cols[0] + 4, y + 6.5);
  doc.text('QTÉ', cols[1] + 4, y + 6.5);
  doc.text('PRIX HT', cols[2] + 22, y + 6.5, { align: 'right' });
  doc.text('TOTAL HT', L - marge - 4, y + 6.5, { align: 'right' });

  y += 10;
  doc.setFillColor(...GRIS_CLAIR);
  doc.rect(marge, y, L - 2 * marge, 16, 'F');
  doc.setTextColor(...TEXTE);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(10);
  doc.text(`Commande ${f.commandeId}`, cols[0] + 4, y + 6.5);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(8.5);
  doc.setTextColor(...GRIS);
  doc.text('Produits artisanaux tunisiens', cols[0] + 4, y + 11.5);
  doc.setFontSize(10);
  doc.setTextColor(...TEXTE);
  doc.text('1', cols[1] + 4, y + 9);
  doc.text(tnd(f.montantHT), cols[2] + 22, y + 9, { align: 'right' });
  doc.setFont('helvetica', 'bold');
  doc.text(tnd(f.montantHT), L - marge - 4, y + 9, { align: 'right' });

  // ---------- Totaux ----------
  y += 26;
  const xT = 120;
  const ligneTotal = (libelle: string, valeur: string, gras = false) => {
    doc.setFont('helvetica', gras ? 'bold' : 'normal');
    doc.setFontSize(10);
    doc.setTextColor(...(gras ? TEXTE : GRIS));
    doc.text(libelle, xT, y);
    doc.setTextColor(...TEXTE);
    doc.text(valeur, L - marge - 4, y, { align: 'right' });
    y += 7;
  };
  ligneTotal('Total HT', `${tnd(f.montantHT)} TND`);
  ligneTotal('TVA (19 %)', `${tnd(f.tva)} TND`);
  y += 1;
  doc.setFillColor(...VERT);
  doc.roundedRect(xT - 4, y - 5, L - marge - xT + 4, 13, 2, 2, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(12);
  doc.setTextColor(255, 255, 255);
  doc.text('TOTAL TTC', xT, y + 3.2);
  doc.text(`${tnd(f.montantTTC)} TND`, L - marge - 4, y + 3.2, { align: 'right' });

  // ---------- Tampon PAYEE ----------
  const payee = !t || (t.statut !== 'REFUSEE' && t.statut !== 'EN_ATTENTE');
  const rembourse = t?.statut?.startsWith('REMBOURSEE');
  const tampon = rembourse ? (t!.statut === 'REMBOURSEE' ? 'REMBOURSÉE' : 'REMB. PARTIEL') : payee ? 'PAYÉE' : 'EN ATTENTE';
  const coul: RGB = rembourse ? [139, 111, 214] : payee ? VERT : [212, 147, 31];
  doc.setDrawColor(...coul);
  doc.setTextColor(...coul);
  doc.setLineWidth(1);
  doc.roundedRect(marge + 6, y - 14, 56, 18, 2, 2, 'S');
  doc.setLineWidth(0.3);
  doc.roundedRect(marge + 7.5, y - 12.5, 53, 15, 1.5, 1.5, 'S');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(tampon.length > 8 ? 13 : 17);
  doc.text(tampon, marge + 34, y - 3, { align: 'center' });
  doc.setFontSize(7);
  doc.setFont('helvetica', 'normal');
  doc.text(t ? date(t.dateCreation, true) : date(f.dateEmission), marge + 34, y + 1.5, { align: 'center' });

  // ---------- Montant en clair et mentions ----------
  y += 24;
  doc.setDrawColor(225, 228, 234);
  doc.setLineWidth(0.3);
  doc.line(marge, y, L - marge, y);
  y += 8;
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9.5);
  doc.setTextColor(...TEXTE);
  doc.text('Informations de paiement', marge, y);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9);
  doc.setTextColor(...GRIS);
  const infos = [
    `Paiement traité par le microservice Paiement de TuniCraft${t ? ` (transaction n° ${t.id})` : ''}.`,
    "Commande vérifiée auprès du service Commandes, paiement notifié par RabbitMQ.",
    'Document généré automatiquement : paiement simulé, à des fins de démonstration.',
  ];
  infos.forEach((l, i) => doc.text(l, marge, y + 6 + i * 5));

  // ---------- Pied de page ----------
  doc.setFillColor(...GRIS_CLAIR);
  doc.rect(0, 277, L, 20, 'F');
  doc.setFillColor(...VERT);
  doc.rect(0, 277, L, 0.8, 'F');
  doc.setFontSize(8);
  doc.setTextColor(...GRIS);
  doc.text('TuniCraft · Merci pour votre soutien à l’artisanat tunisien', marge, 287);
  doc.text(`${f.numero} · page 1/1`, L - marge, 287, { align: 'right' });

  doc.setProperties({ title: `Facture ${f.numero}`, author: 'TuniCraft', subject: `Commande ${f.commandeId}` });
  doc.save(`${f.numero}.pdf`);
}
