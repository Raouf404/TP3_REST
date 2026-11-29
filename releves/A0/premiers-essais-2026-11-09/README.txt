Premiers essais de l'étape A0.1, faits à la main le 9 novembre 2026 (curl 8.5.0), sans le paramètre limit=1.
Les deux essais de requête conditionnelle (04, 05) montrent le piège décrit dans le compte-rendu (A0.1) :
l'ETag W/"..." écrit entre guillemets doubles dans une chaîne elle-même entre guillemets doubles est coupé par
le shell ; curl prend W/... pour un nom d'hôte (« Could not resolve host: W ») et renvoie la requête sans
condition, d'où un 200 au lieu d'un 304. Les relevés de référence sont ceux du dossier parent (releverA0.sh).
