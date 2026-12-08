/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.util.Optional;
import java.util.Set;

/**
 * Packaging typologies of the Citeo Pro nomenclature, read from the GS1 packaging type code of a
 * packaging ({@code gs1:packagingTypeCode}). The labels are the values of the Citeo nomenclature:
 * the identification template only accepts them as they are written.
 *
 * @author matthieu
 */
public enum CiteoProTypology {

	PALLETS("Palettes, chevalets, fardeaux", "PX"),
	IBC_INNER("IBC/GRV - conteneur intérieur", "AA"),
	CRATES("Bacs, caisses, cartons, octabins, réhausses", "BK", "BX", "CG", "CR", "CS", "CT", "PB"),
	PAILS("Seaux, pots, bocaux", "BJ", "JR", "PT"),
	CANS("Bidons, jerricans, bouteilles, bonbonnes, flacons, briques", "BO", "BRI", "JG"),
	DRUMS("Fûts, tonnelets, boîtes de conserve", "BA", "CNG"),
	BIG_BAGS("Big bags, sacs de grande contenance >100L", "ZU"),
	POUCHES("Poches, emballages souples", "BG", "EN", "PO"),
	FILMS("Films, emballages souples de palettisation, housses", "STR", "SW", "WRP"),
	SEPARATORS("Emballages de séparation", "PU"),
	STRAPS("Cerclages, sangles de sécurité, filets, étiquettes seules (collées directement sur le produit ou ayant une fonction de regroupement)",
			"NT", "X11"),
	REELS("Tourets, tambours, mandrins, tubes", "CY", "RL", "RO", "TU"),
	DISPLAYS("Présentoirs de vente", "RK"),
	AEROSOLS("Aerosols, récipients pour gaz comprimés ou liquéfiés", "AE"),
	OTHERS("Autres");

	private final String label;

	private final Set<String> gs1Codes;

	CiteoProTypology(String label, String... gs1Codes) {
		this.label = label;
		this.gs1Codes = Set.of(gs1Codes);
	}

	/**
	 * @return the value of the Citeo nomenclature
	 */
	public String getLabel() {
		return label;
	}

	/**
	 * @param gs1Code a GS1 packaging type code, may be {@code null}
	 * @return the typology of that code, {@link #OTHERS} for a code the nomenclature has no place for,
	 *         empty when no code is stated
	 */
	public static Optional<CiteoProTypology> ofGs1Code(String gs1Code) {
		if ((gs1Code == null) || gs1Code.isBlank()) {
			return Optional.empty();
		}
		for (CiteoProTypology typology : values()) {
			if (typology.gs1Codes.contains(gs1Code.trim())) {
				return Optional.of(typology);
			}
		}
		return Optional.of(OTHERS);
	}
}
