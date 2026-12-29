package com.example.data.local

data class PcgAccountDef(
    val code: String,
    val label: String,
    val group: String,
    val defaultVatRate: Double = 20.0,
)

val PCG_CLASS6_ACCOUNTS: List<PcgAccountDef> = listOf(
    // 60 - Achats & Approvisionnements
    PcgAccountDef("601000", "Achats matières premières", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("602600", "Emballages perdus", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("604000", "Achats d'études et prestations de services", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("604500", "Services & Hébergements informatiques", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606110", "Eau", "60 - ACHATS & APPROVISIONNEMENTS", 5.5),
    PcgAccountDef("606120", "Électricité", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606130", "Gaz", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606101", "Carburant Gazole (80% TVA déductible)", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606102", "Carburant Essence (sans TVA)", "60 - ACHATS & APPROVISIONNEMENTS", 0.0),
    PcgAccountDef("606300", "Fournitures d'entretien", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606310", "Fourniture petit équipement", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("606400", "Fournitures administratives", "60 - ACHATS & APPROVISIONNEMENTS"),
    PcgAccountDef("607000", "Achats de marchandises", "60 - ACHATS & APPROVISIONNEMENTS"),
    // 61 - Services extérieurs
    PcgAccountDef("611000", "Sous-traitance générale", "61 - SERVICES EXTÉRIEURS", 0.0),
    PcgAccountDef("612000", "Redevances crédit bail", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("613200", "Locations immobilières", "61 - SERVICES EXTÉRIEURS", 0.0),
    PcgAccountDef("613210", "Domiciliation Entreprise", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("613500", "Locations mobilières", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("613510", "Location Logiciels-Serveurs", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("613520", "Location Terminal Paiement", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("614000", "Charges locatives", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("615200", "Entretien constructions", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("615500", "Entretien matériel roulant", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("615600", "Entretien réparation divers", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("615800", "Maintenance", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("616100", "Assurances décès s/emprunt", "61 - SERVICES EXTÉRIEURS", 0.0),
    PcgAccountDef("616200", "Assurances multirisques", "61 - SERVICES EXTÉRIEURS", 0.0),
    PcgAccountDef("616300", "Assurances transport", "61 - SERVICES EXTÉRIEURS", 0.0),
    PcgAccountDef("618100", "Documentation générale", "61 - SERVICES EXTÉRIEURS", 5.5),
    PcgAccountDef("618300", "Frais colloques & séminaires", "61 - SERVICES EXTÉRIEURS"),
    PcgAccountDef("618500", "Stage formation personnel", "61 - SERVICES EXTÉRIEURS", 0.0),
    // 62 - Autres services extérieurs & frais
    PcgAccountDef("622600", "Honoraires comptables", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("622610", "Honoraires commissaires aux comptes", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("622620", "Honoraires divers", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("622700", "Frais d'actes contentieux", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("623100", "Annonces & insertions", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("623200", "Annonces-Pub Internet", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("623400", "Cadeaux clients TVA Déductible", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("623800", "Pourboires dons courants", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 0.0),
    PcgAccountDef("624100", "Transports sur achats", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("624200", "Transports sur ventes", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("625100", "Voyages & déplacements", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("625110", "Transport de Personnes", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 10.0),
    PcgAccountDef("625120", "Hôtel", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 10.0),
    PcgAccountDef("625600", "Restaurant sans client (TVA Non Déd.)", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 0.0),
    PcgAccountDef("625610", "Restaurant avec client", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 10.0),
    PcgAccountDef("625130", "Autoroutes - Péages", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("625140", "Parking", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("625150", "Indemnités Kilométriques - IK", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 0.0),
    PcgAccountDef("625620", "Réceptions", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("626100", "Affranchissements", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 0.0),
    PcgAccountDef("626200", "Téléphone", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("626300", "Internet", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("627100", "Autres services bancaires", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    PcgAccountDef("628100", "Cotisations", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS", 0.0),
    PcgAccountDef("628500", "Frais recrutement personnel", "62 - AUTRES SERVICES EXTÉRIEURS & FRAIS"),
    // 63 - Impôts et taxes
    PcgAccountDef("631100", "Taxe sur les salaires", "63 - IMPÔTS ET TAXES", 0.0),
    PcgAccountDef("631200", "Taxe d'apprentissage", "63 - IMPÔTS ET TAXES", 0.0),
    PcgAccountDef("635110", "CET CVAE / CFE", "63 - IMPÔTS ET TAXES", 0.0),
    PcgAccountDef("635120", "Taxe foncière", "63 - IMPÔTS ET TAXES", 0.0),
    PcgAccountDef("635400", "Timbres fiscaux", "63 - IMPÔTS ET TAXES", 0.0),
    // 64 - Charges de personnel
    PcgAccountDef("641400", "Prime stagiaire", "64 - CHARGES DE PERSONNEL", 0.0),
    PcgAccountDef("644000", "Rémunération travail exploitant", "64 - CHARGES DE PERSONNEL", 0.0),
    PcgAccountDef("645100", "Mutuelle", "64 - CHARGES DE PERSONNEL", 0.0),
    PcgAccountDef("645200", "Cotisations Sécurité sociale indépendants", "64 - CHARGES DE PERSONNEL", 0.0),
    // 65 - Autres charges de gestion courante
    PcgAccountDef("651800", "Droits d'auteurs & reproduction", "65 - AUTRES CHARGES DE GESTION COURANTE", 0.0),
    PcgAccountDef("658000", "Charges diverses de gestion courante", "65 - AUTRES CHARGES DE GESTION COURANTE", 0.0),
    // 66 - Charges financières
    PcgAccountDef("661100", "Intérêts des emprunts", "66 - CHARGES FINANCIÈRES", 0.0),
    // 67 - Charges exceptionnelles
    PcgAccountDef("671100", "Pénal. amendes fiscales & pénales déductibles", "67 - CHARGES EXCEPTIONNELLES", 0.0),
    PcgAccountDef("671200", "Pénal. amendes fiscales & pénales non déductibles", "67 - CHARGES EXCEPTIONNELLES", 0.0),
    PcgAccountDef("671310", "Dons libéralités déductibles", "67 - CHARGES EXCEPTIONNELLES", 0.0),
    PcgAccountDef("671320", "Dons libéralités non déductibles", "67 - CHARGES EXCEPTIONNELLES", 0.0),
    PcgAccountDef("678000", "Charges exceptionnelles diverses", "67 - CHARGES EXCEPTIONNELLES", 0.0),
    // 68 - Dotations aux amortissements
    PcgAccountDef("681120", "Dotations aux amortissements des immobilisations", "68 - DOTATIONS AUX AMORTISSEMENTS", 0.0),
    // 69 - Impôts sur les bénéfices
    PcgAccountDef("695000", "Impôts sur les bénéfices", "69 - IMPÔTS SUR LES BÉNÉFICES", 0.0),
)

val PCG_BASE: Map<String, String> = mapOf(
    "101000" to "Capital",
    "108000" to "Compte de l'exploitant",
    "106800" to "Autres réserves",
    "110000" to "Report à nouveau (solde créditeur)",
    "119000" to "Report à nouveau (solde débiteur)",
    "120000" to "Résultat de l'exercice (bénéfice)",
    "129000" to "Résultat de l'exercice (perte)",
    "164000" to "Emprunts auprès des établissements de crédit",
    "168000" to "Autres emprunts et dettes assimilées",
    "205000" to "Concessions, brevets, licences",
    "208000" to "Autres immobilisations incorporelles",
    "213000" to "Constructions",
    "215400" to "Matériel industriel",
    "218200" to "Matériel de transport",
    "218300" to "Matériel de bureau et informatique",
    "218400" to "Mobilier",
    "238000" to "Avances et acomptes sur immobilisations corporelles",
    "275000" to "Dépôts et cautionnements versés",
    "281820" to "Amortissements matériel de transport",
    "281830" to "Amortissements matériel de bureau et informatique",
    "311000" to "Matières premières",
    "370000" to "Stocks de marchandises",
    "401000" to "Fournisseurs",
    "404000" to "Fournisseurs d'immobilisations",
    "408000" to "Fournisseurs - factures non parvenues",
    "409100" to "Fournisseurs - avances et acomptes versés",
    "411000" to "Clients",
    "416000" to "Clients douteux ou litigieux",
    "418000" to "Clients - factures à établir",
    "419100" to "Clients - avances et acomptes reçus",
    "421000" to "Personnel - rémunérations dues",
    "425000" to "Personnel - avances et acomptes",
    "431000" to "Sécurité sociale",
    "437000" to "Autres organismes sociaux",
    "438000" to "Charges sociales à payer",
    "442000" to "État - impôts et taxes retenus à la source",
    "444000" to "État - impôt sur les bénéfices",
    "445510" to "TVA à décaisser",
    "445620" to "TVA déductible sur immobilisations",
    "445660" to "TVA déductible sur autres biens et services",
    "445670" to "Crédit de TVA à reporter",
    "445710" to "TVA collectée",
    "445830" to "TVA - remboursement demandé",
    "447000" to "Autres impôts, taxes et versements assimilés",
    "455000" to "Associés - comptes courants",
    "467000" to "Autres comptes débiteurs ou créditeurs",
    "471000" to "Compte d'attente",
    "486000" to "Charges constatées d'avance",
    "487000" to "Produits constatés d'avance",
    "512000" to "Banque",
    "512100" to "QONTO (compte bancaire)",
    "531000" to "Caisse",
    "580000" to "Virements internes",
    "701000" to "Ventes de produits finis",
    "706000" to "Prestations de services",
    "707000" to "Ventes de marchandises",
    "708000" to "Produits des activités annexes",
    "709000" to "Rabais, remises et ristournes accordés",
    "740000" to "Subventions d'exploitation",
    "758000" to "Produits divers de gestion courante",
    "761000" to "Produits de participations",
    "768000" to "Autres produits financiers",
    "771000" to "Produits exceptionnels sur opérations de gestion",
    "775000" to "Produits des cessions d'éléments d'actif",
    "781000" to "Reprises sur amortissements et provisions",
    "641000" to "Rémunérations du personnel",
    "645000" to "Charges de sécurité sociale et de prévoyance",
    "646000" to "Cotisations personnelles de l'exploitant (mutuelle, prévoyance)",
    "681100" to "Dotations aux amortissements",
    "691000" to "Participation des salariés",
)

val PCG_CLASS_LABELS: Map<Char, String> = mapOf(
    '1' to "Capitaux",
    '2' to "Immobilisations",
    '3' to "Stocks",
    '4' to "Tiers",
    '5' to "Financiers",
    '6' to "Charges",
    '7' to "Produits",
)

val FEC_JOURNAL_LABELS: Map<String, String> = mapOf(
    "VE" to "Journal des ventes",
    "AC" to "Journal des achats",
    "BQ" to "Journal de banque",
    "OD" to "Opérations diverses",
    "AN" to "À nouveaux",
)

val NO_VAT_ACCOUNTS: Set<String> = setOf("611000", "625600")
val TVA_RATES_FULL: List<Double> = listOf(20.0, 10.0, 5.5, 13.0, 2.1, 0.0)
val TVA_DECL_RATES: List<Double> = listOf(20.0, 10.0, 5.5, 13.0, 2.1)
val OPERATION_NATURES: List<String> = listOf(
    "Prestation de services",
    "Livraison de biens",
    "Mixte (biens et services)",
)

val COUNTRIES_FR: List<String> = listOf(
    "France", "Belgique", "Suisse", "Luxembourg", "Allemagne",
    "Espagne", "Italie", "Portugal", "Pays-Bas", "Royaume-Uni",
    "Maroc", "Algérie", "Tunisie",
)

fun isSupplierAccount(code: String): Boolean =
    code.startsWith("60") || code.startsWith("61") || code.startsWith("62") || code.startsWith("65")

fun resolvePcgName(code: String, bankName: String = "QONTO", customAccounts: Map<String, String> = emptyMap()): String {
    customAccounts[code]?.let { return it }
    if (code == "512100" || code == "512000") {
        return "${bankName.ifBlank { "Banque" }} (compte bancaire)"
    }
    PCG_BASE[code]?.let { return it }
    PCG_CLASS6_ACCOUNTS.firstOrNull { it.code == code }?.let { return it.label }
    val prefix4 = code.take(4)
    PCG_BASE.entries.firstOrNull { it.key.take(4) == prefix4 }?.let { return it.value }
    return "Compte $code"
}

/** Calcul officiel du n° de TVA intracommunautaire français depuis un SIREN/SIRET */
fun frVatFromSiretOrSiren(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.length < 9) return ""
    val siren = digits.take(9)
    val sirenNum = siren.toLongOrNull() ?: return ""
    val key = ((12 + 3 * (sirenNum % 97)) % 97).toInt()
    return "FR${key.toString().padStart(2, '0')}$siren"
}

fun formatSiren(raw: String): String {
    val d = raw.filter { it.isDigit() }.take(9)
    return if (d.length == 9) "${d.substring(0, 3)} ${d.substring(3, 6)} ${d.substring(6, 9)}" else d
}

fun validateLegalVat(vatRaw: String, sirenRaw: String): String? {
    val vat = vatRaw.replace("\\s".toRegex(), "").uppercase()
    if (vat.isEmpty()) return null
    val siren = sirenRaw.filter { it.isDigit() }.take(9)
    if (!Regex("^[A-Z]{2}[0-9A-Z]{2,13}$").matches(vat)) {
        return "N° de TVA intracommunautaire invalide (ex. FR12345678901)."
    }
    if (vat.startsWith("FR")) {
        if (!Regex("^FR[0-9A-Z]{2}\\d{9}$").matches(vat)) {
            return "Un n° de TVA français comporte FR + 2 caractères + 9 chiffres SIREN."
        }
        if (siren.length == 9 && vat.substring(4) != siren) {
            return "Le n° de TVA ne correspond pas au SIREN ($siren)."
        }
        if (vat.substring(2, 4).all { it.isDigit() }) {
            val expected = frVatFromSiretOrSiren(vat.substring(4))
            if (expected.isNotEmpty() && expected != vat) {
                return "Clé de TVA incorrecte : attendu $expected."
            }
        }
    }
    return null
}

data class BankRule(
    val regex: Regex,
    val account: String,
    val vatRate: Double,
    val note: String,
)

val GEN_PURCHASE_RULES: List<BankRule> = listOf(
    BankRule(
        Regex("FRAIS BANCAIRE|COMMISSION|COTISATION CARTE|ABONNEMENT QONTO|QONTO ABONNEMENT|QONTO.*FRAIS|AGIOS|FRAIS DE TENUE", RegexOption.IGNORE_CASE),
        "627100", 20.0, "Services bancaires : TVA à vérifier",
    ),
    BankRule(Regex("FIBRE|INTERNET|\\bBOX\\b", RegexOption.IGNORE_CASE), "626300", 20.0, ""),
    BankRule(Regex("ORANGE|\\bSFR\\b|BOUYGUES|BOUYGTEL|\\bFREE\\b|SOSH|LYCAMOBILE|TELEPHONE", RegexOption.IGNORE_CASE), "626200", 20.0, ""),
    BankRule(
        Regex("TOTALENERGIES|TOTAL ENERGIES|\\bESSO\\b|\\bSHELL\\b|\\bAVIA\\b|CARBURANT|STATION|\\bBP\\b|DYNEFF", RegexOption.IGNORE_CASE),
        "606101", 20.0, "Carburant : gazole (80% TVA) ou essence ? à vérifier",
    ),
    BankRule(Regex("EASYPARK|PARKING|INDIGO|Q-?PARK|SAEMES|ONEPARK", RegexOption.IGNORE_CASE), "625140", 20.0, ""),
    BankRule(Regex("VINCI|\\bASF\\b|COFIROUTE|AUTOROUTE|SANEF|ESCOTA|PEAGE|ULYS|APRR", RegexOption.IGNORE_CASE), "625130", 20.0, ""),
    BankRule(
        Regex("MC ?DONALD|BURGER|B\\.? ?KING|\\bQUICK\\b|SUBWAY|DELICE|PANETIERE|PANETERIE|BOULANGERIE|BRASSERIE|RESTAURANT|\\bKFC\\b|MONOP|SNACK|PIZZA|SUSHI", RegexOption.IGNORE_CASE),
        "625600", 0.0, "Restaurant sans client : TVA non déductible",
    ),
    BankRule(
        Regex("LEROY ?MERLIN|CASTORAMA|BRICO|GEDIMAT|POINT ?P|BIGMAT|PROLIANS|HYGIENE|NETTOYAGE|ENTRETIEN|WURTH", RegexOption.IGNORE_CASE),
        "606300", 20.0, "",
    ),
    BankRule(
        Regex("AMAZON|CDISCOUNT|LDLC|BOULANGER|DARTY|\\bFNAC\\b|MANOMANO|GIFI", RegexOption.IGNORE_CASE),
        "606310", 20.0, "Petit équipement (immobilisation si > 500 € HT)",
    ),
    BankRule(Regex("PAPETERIE|BUREAU ?VALLEE|OFFICE ?DEPOT|STAPLES", RegexOption.IGNORE_CASE), "606400", 20.0, ""),
    BankRule(Regex("LA ?POSTE|COLISSIMO|CHRONOPOST|TIMBRE", RegexOption.IGNORE_CASE), "626100", 20.0, ""),
    BankRule(Regex("MAAF SANTE|MUTUELLE|HARMONIE|MALAKOFF|\\bALAN\\b", RegexOption.IGNORE_CASE), "646000", 0.0, "Mutuelle santé exploitant"),
    BankRule(Regex("\\bAXA\\b|\\bMAIF\\b|\\bMMA\\b|ALLIANZ|GROUPAMA|HISCOX|GENERALI|MACIF|ASSURANCE", RegexOption.IGNORE_CASE), "616200", 0.0, "Assurance exonérée de TVA"),
    BankRule(Regex("EXPERT ?COMPTA|CABINET ?COMPTA|COMPTABLE|COMPTALIA|HONORAIRES", RegexOption.IGNORE_CASE), "622600", 20.0, ""),
    BankRule(Regex("DOMICILIATION", RegexOption.IGNORE_CASE), "613210", 20.0, ""),
    BankRule(Regex("LOYER|\\bBAIL\\b|LOCATION \\(BUREAU|LOCAL\\)", RegexOption.IGNORE_CASE), "613200", 0.0, ""),
    BankRule(Regex("JEPILOTE|MICROSOFT|GOOGLE|ADOBE|\\bOVH\\b|SHOPIFY|DROPBOX|\\bZOOM\\b|CANVA|OPENAI|ANTHROPIC|CLAUDE|LOGICIEL", RegexOption.IGNORE_CASE), "613510", 20.0, ""),
    BankRule(Regex("GARAGE|NORAUTO|MIDAS|SPEEDY|FEU ?VERT|EUROMASTER|PNEU|CARROSSERIE", RegexOption.IGNORE_CASE), "615500", 20.0, ""),
    BankRule(Regex("SOUS.?TRAITANCE", RegexOption.IGNORE_CASE), "611000", 0.0, "Sous-traitance : sans TVA"),
)

data class BankSuggestion(
    val account: String,
    val vatRate: Double,
    val confidence: String, // "high", "medium", "low"
    val note: String,
    val typeLabel: String, // "Achat", "TVA", "URSSAF", "Exploitant", "Impôt", "À qualifier"
    val supplierGuess: String,
)

fun genTypeFor(account: String): String = when {
    account == "445510" || account == "445830" || account == "471000" -> "TVA"
    account.startsWith("431") || account.startsWith("6452") -> "URSSAF"
    account.startsWith("108") -> "Exploitant"
    account.startsWith("63") -> "Impôt"
    isSupplierAccount(account) -> "Achat"
    else -> "À qualifier"
}

fun suggestFromBankLabel(label: String, amount: Double, knownSuppliers: List<String> = emptyList()): BankSuggestion? {
    val isOut = amount < 0
    val cleanLabel = label
        .replace(Regex("^(PRLV SEPA|PRLV|PRELEVEMENT|CARTE|CB|VIR SEPA|VIR INST|VIREMENT|VIR|PAIEMENT|ACHAT CB)\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(70)
    val supplierDefault = cleanLabel.split(" ").take(4).joinToString(" ")

    if (!isOut) {
        if (Regex("\\bTVA\\b", RegexOption.IGNORE_CASE).containsMatchIn(label) &&
            Regex("REMBOURS|RESTITUTION|CREDIT|DGFIP|IMPOT|FINANCES PUBLIQUES", RegexOption.IGNORE_CASE).containsMatchIn(label)
        ) {
            return BankSuggestion("445830", 0.0, "high", "Remboursement crédit de TVA", "TVA", "DGFiP - TVA")
        }
        if (Regex("URSSAF|CIPAV|\\bSSI\\b|SECURITE SOCIALE DES INDEP", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
            return BankSuggestion("645200", 0.0, "high", "Remboursement cotisations URSSAF", "URSSAF", "URSSAF")
        }
        return null
    }

    if (Regex("\\bTVA\\b|\\bCA3\\b|\\bCA12\\b", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("445510", 0.0, "high", "Paiement de TVA (DGFiP)", "TVA", "DGFiP - TVA")
    }
    if (Regex("\\bCFE\\b|COTISATION FONCIERE", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("635110", 0.0, "medium", "Cotisation foncière des entreprises", "Impôt", "DGFiP")
    }
    if (Regex("TAXE FONCIERE", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("635120", 0.0, "medium", "Taxe foncière", "Impôt", "DGFiP")
    }
    if (Regex("DGFIP|FINANCES PUBLIQUES|TRESOR PUBLIC|SERVICE DES IMPOTS", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("471000", 0.0, "low", "DGFiP sans mention TVA : à qualifier", "Impôt", "DGFiP")
    }
    if (Regex("URSSAF|CIPAV|\\bSSI\\b|SECURITE SOCIALE DES INDEP|CARSAT", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("645200", 0.0, "high", "Cotisations sociales exploitant", "URSSAF", "URSSAF")
    }
    if (Regex("^JACQUET( HALY)?|ENVOYE DEPUIS QONTO|SALAIRE|REMUNERATION|\\bGERANT\\b|\\bEXPLOITANT\\b|PRELEVEMENT PERSO", RegexOption.IGNORE_CASE).containsMatchIn(label)) {
        return BankSuggestion("108000", 0.0, "medium", "Prélèvement personnel exploitant", "Exploitant", "Exploitant")
    }

    val matchedSupplier = knownSuppliers.firstOrNull { it.length >= 3 && label.contains(it, ignoreCase = true) }
    for (rule in GEN_PURCHASE_RULES) {
        if (rule.regex.containsMatchIn(label)) {
            return BankSuggestion(
                account = rule.account,
                vatRate = rule.vatRate,
                confidence = "medium",
                note = rule.note,
                typeLabel = genTypeFor(rule.account),
                supplierGuess = matchedSupplier ?: supplierDefault,
            )
        }
    }
    return BankSuggestion("606300", 20.0, "low", "Aucune règle reconnue : compte à vérifier", "Achat", matchedSupplier ?: supplierDefault)
}

fun guessPaymentModeFromBankLabel(label: String): String = when {
    Regex("^(CB|CARTE|ACHAT CB)\\b", RegexOption.IGNORE_CASE).containsMatchIn(label) -> "Carte bancaire"
    Regex("^(PRLV|PRELEVEMENT)", RegexOption.IGNORE_CASE).containsMatchIn(label) -> "Prélèvement"
    Regex("CHEQUE|CHQ", RegexOption.IGNORE_CASE).containsMatchIn(label) -> "Chèque"
    else -> "Virement"
}

/** Lignes officielles du Compte de résultat (PCG) */
data class CrRowDef(
    val id: String = "",
    val label: String,
    val prefixes: List<String> = emptyList(),
    val side: String = "", // "P" = produit, "C" = charge
    val isHeader: Boolean = false,
    val isTotal: Boolean = false,
    val strong: Boolean = false,
)

val CR_ROWS: List<CrRowDef> = listOf(
    CrRowDef(id = "ventes_march", label = "Ventes de marchandises", prefixes = listOf("707"), side = "P"),
    CrRowDef(id = "prod_biens", label = "Production vendue de biens", prefixes = listOf("701", "702", "703"), side = "P"),
    CrRowDef(id = "prod_serv", label = "Production vendue de services", prefixes = listOf("704", "705", "706", "708", "709"), side = "P"),
    CrRowDef(id = "ca", label = "CHIFFRE D'AFFAIRES NET", isTotal = true),
    CrRowDef(id = "prod_stock", label = "Production stockée", prefixes = listOf("71"), side = "P"),
    CrRowDef(id = "prod_immo", label = "Production immobilisée", prefixes = listOf("72"), side = "P"),
    CrRowDef(id = "subv", label = "Subventions d'exploitation", prefixes = listOf("74"), side = "P"),
    CrRowDef(id = "reprises", label = "Reprises amortissements & transferts", prefixes = listOf("781", "791", "79"), side = "P"),
    CrRowDef(id = "autres_prod", label = "Autres produits", prefixes = listOf("75"), side = "P"),
    CrRowDef(id = "prod_expl", label = "PRODUITS D'EXPLOITATION", isTotal = true),
    CrRowDef(id = "ach_march", label = "Achats de marchandises", prefixes = listOf("607"), side = "C"),
    CrRowDef(id = "var_march", label = "Variation de stock (marchandises)", prefixes = listOf("6037"), side = "C"),
    CrRowDef(id = "ach_mat", label = "Achats matières & approvisionnements", prefixes = listOf("601", "602"), side = "C"),
    CrRowDef(id = "var_mat", label = "Variation de stock (matières)", prefixes = listOf("6031", "6032"), side = "C"),
    CrRowDef(id = "autres_ach", label = "Autres achats et charges externes", prefixes = listOf("604", "605", "606", "608", "609", "61", "62", "60"), side = "C"),
    CrRowDef(id = "impots", label = "Impôts, taxes et versements assimilés", prefixes = listOf("63"), side = "C"),
    CrRowDef(id = "salaires", label = "Salaires et traitements", prefixes = listOf("641", "642", "643", "644", "64"), side = "C"),
    CrRowDef(id = "soc", label = "Charges sociales", prefixes = listOf("645", "646", "647", "648"), side = "C"),
    CrRowDef(label = "DOTATIONS D'EXPLOITATION", isHeader = true),
    CrRowDef(id = "dot_amort", label = "Dotations aux amortissements", prefixes = listOf("6811", "6812", "68"), side = "C"),
    CrRowDef(id = "dot_prov_immo", label = "Provisions sur immobilisations", prefixes = listOf("6816"), side = "C"),
    CrRowDef(id = "dot_prov_circ", label = "Provisions sur actif circulant", prefixes = listOf("6817"), side = "C"),
    CrRowDef(id = "dot_prov_risq", label = "Provisions pour risques & charges", prefixes = listOf("6815"), side = "C"),
    CrRowDef(id = "autres_chg", label = "Autres charges", prefixes = listOf("65"), side = "C"),
    CrRowDef(id = "chg_expl", label = "CHARGES D'EXPLOITATION", isTotal = true),
    CrRowDef(id = "res_expl", label = "RÉSULTAT D'EXPLOITATION", isTotal = true, strong = true),
    CrRowDef(label = "OPÉRATIONS FINANCIÈRES & EXCEPTIONNELLES", isHeader = true),
    CrRowDef(id = "prod_fin", label = "Produits financiers", prefixes = listOf("76"), side = "P"),
    CrRowDef(id = "chg_fin", label = "Charges financières", prefixes = listOf("66"), side = "C"),
    CrRowDef(id = "res_fin", label = "Résultat financier", isTotal = true),
    CrRowDef(id = "prod_exc", label = "Produits exceptionnels", prefixes = listOf("77", "787"), side = "P"),
    CrRowDef(id = "chg_exc", label = "Charges exceptionnelles", prefixes = listOf("67", "687"), side = "C"),
    CrRowDef(id = "res_exc", label = "Résultat exceptionnel", isTotal = true),
    CrRowDef(id = "is", label = "Impôts sur les bénéfices", prefixes = listOf("69"), side = "C"),
    CrRowDef(id = "tot_prod", label = "TOTAL DES PRODUITS", isTotal = true, strong = true),
    CrRowDef(id = "tot_chg", label = "TOTAL DES CHARGES", isTotal = true, strong = true),
    CrRowDef(id = "resultat", label = "BÉNÉFICE OU PERTE", isTotal = true, strong = true),
)

data class BilanRowDef(
    val kind: String, // "H" header, "R" row, "T" subtotal, "G" grand total
    val id: String = "",
    val label: String,
    val prefixes: List<String> = emptyList(),
    val group: String = "",
    val sumGroups: List<String> = emptyList(),
)

val BILAN_ACTIF_ROWS: List<BilanRowDef> = listOf(
    BilanRowDef("H", label = "IMMOBILISATIONS INCORPORELLES"),
    BilanRowDef("R", "inc_autres", "Immobilisations incorporelles", listOf("201", "203", "205", "206", "207", "208", "20", "237"), "immo"),
    BilanRowDef("H", label = "IMMOBILISATIONS CORPORELLES"),
    BilanRowDef("R", "cor_inst", "Installations, matériel & outillage", listOf("215"), "immo"),
    BilanRowDef("R", "cor_autres", "Autres immo. corporelles (véhicule, bureau)", listOf("211", "212", "213", "214", "218", "21", "231", "232", "23", "238"), "immo"),
    BilanRowDef("H", label = "IMMOBILISATIONS FINANCIÈRES"),
    BilanRowDef("R", "fin_autres", "Dépôts, cautionnements & titres", listOf("26", "27", "275"), "immo"),
    BilanRowDef("T", label = "ACTIF IMMOBILISÉ", sumGroups = listOf("immo")),
    BilanRowDef("H", label = "ACTIF CIRCULANT"),
    BilanRowDef("R", "st_march", "Stocks et en-cours", listOf("31", "32", "33", "34", "35", "37", "3"), "circ"),
    BilanRowDef("R", "cr_cli", "Créances clients et comptes rattachés", listOf("411", "413", "416", "418"), "circ"),
    BilanRowDef("R", "cr_autres", "Autres créances (dont TVA déd./crédit)", listOf("4", "409", "4456", "4458"), "circ"),
    BilanRowDef("R", "div_dispo", "Disponibilités (Banque & Caisse)", listOf("50", "51", "53", "54", "5"), "circ"),
    BilanRowDef("R", "reg_cca", "Charges constatées d'avance", listOf("486"), "circ"),
    BilanRowDef("T", label = "ACTIF CIRCULANT", sumGroups = listOf("circ")),
    BilanRowDef("G", label = "TOTAL ACTIF", sumGroups = listOf("immo", "circ")),
)

val BILAN_PASSIF_ROWS: List<BilanRowDef> = listOf(
    BilanRowDef("H", label = "CAPITAUX PROPRES"),
    BilanRowDef("R", "p_cap", "Capital / Compte de l'exploitant", listOf("101", "102", "103", "106", "108", "10"), "cp"),
    BilanRowDef("R", "p_report", "Report à nouveau", listOf("11", "12"), "cp"),
    BilanRowDef("R", "p_resultat", "Résultat de l'exercice", emptyList(), "cp"),
    BilanRowDef("T", label = "CAPITAUX PROPRES", sumGroups = listOf("cp")),
    BilanRowDef("H", label = "DETTES"),
    BilanRowDef("R", "p_bq", "Emprunts et dettes financières", listOf("16", "17", "455", "519"), "det"),
    BilanRowDef("R", "p_four", "Dettes fournisseurs", listOf("401", "403", "404", "408", "40"), "det"),
    BilanRowDef("R", "p_fisc", "Dettes fiscales et sociales (TVA, URSSAF)", listOf("42", "43", "44"), "det"),
    BilanRowDef("R", "p_autres", "Autres dettes", listOf("45", "46", "47", "487", "4"), "det"),
    BilanRowDef("T", label = "TOTAL DETTES", sumGroups = listOf("det")),
    BilanRowDef("G", label = "TOTAL PASSIF", sumGroups = listOf("cp", "det")),
)
