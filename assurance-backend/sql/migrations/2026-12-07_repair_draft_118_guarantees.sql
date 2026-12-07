-- MySQL/InnoDB. Run after deploying the backend fix, with draft 118 closed to edits.
-- Defaults to report-only. After reviewing the candidates and taking a backup,
-- set @apply_draft_118_repair = 1 in the same session and run the script again.
-- Temporary table DDL does not implicitly commit the repair transaction.
SET @apply_draft_118_repair = COALESCE(@apply_draft_118_repair, 0);
DROP TEMPORARY TABLE IF EXISTS draft_118_guarantee_duplicates;

START TRANSACTION;

SELECT c.id, c.agence_id, c.numero_dossier, c.statut
FROM contrats c
WHERE c.id = 118 AND c.agence_id = 1 AND c.numero_dossier = 'ATS27-0004'
  AND c.statut = 'DRAFT' AND c.contrat_type = 'FLOTTE' AND c.prospection = 1
FOR UPDATE;

CREATE TEMPORARY TABLE draft_118_guarantee_duplicates AS
SELECT g.contrat_id, g.garantie_id, g.vehicule_id, g.remorque_id, g.client_id,
       MIN(g.id) AS keep_id, COUNT(*) AS row_count,
       COUNT(DISTINCT CAST(JSON_ARRAY(
           g.ligne_grille_tarifaire_id, g.mode_selectionne, g.source_valeur_selectionnee,
           g.formule_garantie_personne_id, g.valeur_venale, g.valeur_neuf, g.valeur_glace,
           g.formule, g.montant_deces, g.montant_invalidite, g.montant_frais_medicaux,
           g.montant_frais_hospitalisation, g.montant_frais_funeraires, g.montant_frais_chirurgie,
           g.accessoire, g.capital, g.taux, g.prime, g.taux_franchise, g.franchise_minimale
       ) AS BINARY)) AS distinct_snapshots,
       SUM(EXISTS (SELECT 1 FROM mouvement_garanties mg WHERE mg.contrat_garantie_id = g.id)) AS referenced_rows
FROM contrat_garanties g
JOIN contrats c ON c.id = g.contrat_id
WHERE c.id = 118 AND c.agence_id = 1 AND c.numero_dossier = 'ATS27-0004'
  AND c.statut = 'DRAFT' AND c.contrat_type = 'FLOTTE' AND c.prospection = 1
  AND COALESCE(g.actif, 1) = 1
GROUP BY g.contrat_id, g.garantie_id, g.vehicule_id, g.remorque_id, g.client_id
HAVING COUNT(*) > 1;

SELECT *, (distinct_snapshots = 1 AND referenced_rows = 0) AS eligible
FROM draft_118_guarantee_duplicates
ORDER BY vehicule_id, remorque_id, client_id, garantie_id;

SELECT COALESCE(SUM(row_count - 1), 0) AS expected_deletions
FROM draft_118_guarantee_duplicates
WHERE distinct_snapshots = 1 AND referenced_rows = 0;

DELETE g
FROM contrat_garanties g
JOIN draft_118_guarantee_duplicates d
  ON d.contrat_id = g.contrat_id AND d.garantie_id = g.garantie_id
 AND d.vehicule_id <=> g.vehicule_id
 AND d.remorque_id <=> g.remorque_id
 AND d.client_id <=> g.client_id
LEFT JOIN mouvement_garanties mg ON mg.contrat_garantie_id = g.id
WHERE @apply_draft_118_repair = 1
  AND d.distinct_snapshots = 1 AND d.referenced_rows = 0
  AND g.id <> d.keep_id AND COALESCE(g.actif, 1) = 1
  AND mg.id IS NULL;

SELECT ROW_COUNT() AS rows_deleted;

SELECT g.garantie_id, g.vehicule_id, g.remorque_id, g.client_id, COUNT(*) AS remaining_rows
FROM contrat_garanties g
JOIN contrats c ON c.id = g.contrat_id
WHERE c.id = 118 AND c.agence_id = 1 AND c.numero_dossier = 'ATS27-0004'
  AND c.statut = 'DRAFT' AND c.contrat_type = 'FLOTTE' AND c.prospection = 1
  AND COALESCE(g.actif, 1) = 1
GROUP BY g.garantie_id, g.vehicule_id, g.remorque_id, g.client_id
HAVING COUNT(*) > 1;

COMMIT;
DROP TEMPORARY TABLE draft_118_guarantee_duplicates;
SET @apply_draft_118_repair = 0;
