/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.util.Optional;
import java.util.Set;

/**
 * Material columns of the Citeo Pro identification template ("Recensement" sheet), each gathering
 * the household Citeo categories ({@code pack:pmEcoTaxeCategory}) of the materials it holds.
 *
 * @author matthieu
 */
public enum CiteoProMaterialFamily {

	/** Wood, cork */
	WOOD("7.1"),
	/** Paper-carton, bricks included */
	PAPER("3", "4"),
	/** Steel, stainless steel included */
	STEEL("1"),
	/** Aluminium */
	ALUMINIUM("2"),
	/** Other materials: non-household glass, textile, ceramics */
	OTHER("5", "7.2", "7.3"),
	/** Rigid PET */
	PET_RIGID("6.1", "6.2.3", "6.3.3"),
	/** Flexible PET, which the household categories do not tell apart */
	PET_FLEXIBLE(),
	/** Rigid PE (HDPE) */
	PE_RIGID("6.2.1", "6.3.1"),
	/** Flexible PE (LDPE) */
	PE_FLEXIBLE("6.4"),
	/** Rigid PP */
	PP_RIGID("6.2.2", "6.3.2"),
	/** Flexible PP */
	PP_FLEXIBLE("6.6.1"),
	/** Rigid PS and XPS */
	PS_XPS("6.5", "6.5.1", "6.5.3"),
	/** Rigid expanded polystyrene */
	PSE("6.5.2"),
	/** Bio-based plastics, read from the compostable category */
	BIOBASED("6.6.3"),
	/** Other rigid plastics: PVC, PC, multi-materials */
	OTHER_RIGID("6.7", "6.7.1", "6.7.2"),
	/** Other flexible plastics, flexible multi-materials included */
	OTHER_FLEXIBLE("6.6", "6.6.2");

	private final Set<String> categories;

	CiteoProMaterialFamily(String... categories) {
		this.categories = Set.of(categories);
	}

	/**
	 * @param category a household Citeo category, may be {@code null}
	 * @return the column of the template that category goes to, empty for an unknown category
	 */
	public static Optional<CiteoProMaterialFamily> ofCategory(String category) {
		if (category != null) {
			for (CiteoProMaterialFamily family : values()) {
				if (family.categories.contains(category.trim())) {
					return Optional.of(family);
				}
			}
		}
		return Optional.empty();
	}
}
