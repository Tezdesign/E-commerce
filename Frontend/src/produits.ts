const image = (fond: string, dessin: string) => 'data:image/svg+xml,' + encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 150"><rect width="200" height="150" fill="${fond}"/>${dessin}</svg>`);

export const PRODUITS = [
  { id: 1, nom: 'Jarre de Nabeul', prix: 45, categorie: 'Poterie', image: image('#f3e3cf',
    '<path d="M80 30h40l-5 18q32 18 22 55-6 27-37 27t-37-27q-10-37 22-55z" fill="#b5482f"/><path d="M66 84q34 16 68 0M68 100q32 15 64 0" stroke="#fff" stroke-width="5" fill="none"/>') },
  { id: 2, nom: 'Margoum de Kairouan', prix: 180, categorie: 'Tissage', image: image('#e9eef4',
    '<rect x="40" y="25" width="120" height="100" fill="#9e2b25"/><path d="M50 75l25-35 25 35 25-35 25 35-25 35-25-35-25 35z" fill="#f4d9a6"/><path d="M40 33h120M40 117h120" stroke="#1d5f8a" stroke-width="7"/>') },
  { id: 3, nom: 'Chéchia traditionnelle', prix: 30, categorie: 'Habillement', image: image('#e4efe3',
    '<path d="M55 110q0-70 45-70t45 70z" fill="#c1272d"/><ellipse cx="100" cy="110" rx="45" ry="9" fill="#8f161c"/><path d="M100 40q35 5 38 45" stroke="#222" stroke-width="5" fill="none"/>') },
  { id: 4, nom: 'Cage de Sidi Bou Saïd', prix: 60, categorie: 'Décoration', image: image('#dcecf8',
    '<path d="M55 65q45-75 90 0v65H55zM70 130V52M85 130V36M100 130V28M115 130V36M130 130V52M55 65h90M55 98h90" fill="none" stroke="#1565a8" stroke-width="4"/>') },
  { id: 5, nom: 'Planche en bois d’olivier', prix: 35, categorie: 'Bois', image: image('#eef0dc',
    '<path d="M40 45h100q15 30 40 20v25q-25-8-40 20H40q-15-32 0-65z" fill="#b98a4e"/><path d="M50 60q45 15 85 0M48 80q50-10 90 5M55 97q35 8 70-2" stroke="#6e4a22" stroke-width="3" fill="none"/>') },
  { id: 6, nom: 'Couffin en halfa', prix: 25, categorie: 'Vannerie', image: image('#f8ecd2',
    '<path d="M45 60h110l-15 70H60z" fill="#c9a25b"/><path d="M70 62q0-45 30-45t30 45" stroke="#8a6630" stroke-width="7" fill="none"/><path d="M50 82h100M55 104h90" stroke="#b5482f" stroke-width="6"/>') },
];
