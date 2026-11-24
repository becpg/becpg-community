/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import java.util.ArrayList;
import java.util.List;

import fr.becpg.repo.RepoConsts;

/**
 * Destination folder of a generated document, relative to its entity (#38287).
 * <p>
 * The path entered on a document type is normalized into folder segments: blanks, a leading <code>./</code>,
 * leading and trailing <code>/</code> and the <code>.</code> and <code>..</code> segments are dropped, so that
 * <code>./SupplierDocuments/x/</code> gives the segments <code>SupplierDocuments</code> and <code>x</code>. An empty
 * path gives the supplier documents folder; <code>.</code> gives the entity itself (no segment).
 * </p>
 *
 * @param segments the folder names or path keys, from the entity down to the destination folder
 */
public record DocumentDestinationPath(List<String> segments) {

	private static final String SEPARATOR = "/";

	private static final String CURRENT_FOLDER = ".";

	private static final String PARENT_FOLDER = "..";

	/**
	 * Parses the destination path entered on a document type.
	 *
	 * @param rawPath the path entered by the user, possibly null or blank
	 * @return the normalized destination path
	 */
	public static DocumentDestinationPath of(String rawPath) {
		if ((rawPath == null) || rawPath.isBlank()) {
			return new DocumentDestinationPath(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS));
		}
		return new DocumentDestinationPath(List.copyOf(toSegments(rawPath)));
	}

	/**
	 * Tells whether the document goes directly into its entity.
	 *
	 * @return true when the path has no folder segment
	 */
	public boolean isEntityRoot() {
		return segments.isEmpty();
	}

	private static List<String> toSegments(String rawPath) {
		List<String> segments = new ArrayList<>();
		for (String part : rawPath.split(SEPARATOR)) {
			String segment = part.trim();
			if (!segment.isEmpty() && !CURRENT_FOLDER.equals(segment) && !PARENT_FOLDER.equals(segment)) {
				segments.add(segment);
			}
		}
		return segments;
	}
}
