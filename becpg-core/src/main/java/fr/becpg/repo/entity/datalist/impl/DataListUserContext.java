package fr.becpg.repo.entity.datalist.impl;

import java.util.function.BooleanSupplier;

/**
 * Facts about the current user that do not change while a data list is being extracted. Each fact is
 * resolved at most once, on first use, so that it is not recomputed for every extracted row.
 *
 * <p>
 * Not thread-safe: an instance belongs to a single extraction, run by a single thread.
 * </p>
 *
 * @author matthieu
 */
final class DataListUserContext {

	private final LazyFlag adminOrSystemManager;

	private final LazyFlag writeLicense;

	private final LazyFlag externalUser;

	/**
	 * Builds a context resolving each fact through the given supplier.
	 *
	 * @param adminOrSystemManager tells whether the current user is an administrator or a system manager
	 * @param writeLicense tells whether the current user holds a write license
	 * @param externalUser tells whether the current user is an external user
	 */
	DataListUserContext(BooleanSupplier adminOrSystemManager, BooleanSupplier writeLicense, BooleanSupplier externalUser) {
		this.adminOrSystemManager = new LazyFlag(adminOrSystemManager);
		this.writeLicense = new LazyFlag(writeLicense);
		this.externalUser = new LazyFlag(externalUser);
	}

	/**
	 * <p>isAdminOrSystemManager.</p>
	 *
	 * @return true when the current user is an administrator or a system manager
	 */
	boolean isAdminOrSystemManager() {
		return adminOrSystemManager.get();
	}

	/**
	 * <p>hasWriteLicense.</p>
	 *
	 * @return true when the current user holds a write license
	 */
	boolean hasWriteLicense() {
		return writeLicense.get();
	}

	/**
	 * <p>isExternalUser.</p>
	 *
	 * @return true when the current user is an external user
	 */
	boolean isExternalUser() {
		return externalUser.get();
	}

	/**
	 * Boolean resolved on first read, then kept.
	 */
	private static final class LazyFlag {

		private final BooleanSupplier supplier;

		private Boolean value;

		private LazyFlag(BooleanSupplier supplier) {
			this.supplier = supplier;
		}

		private boolean get() {
			if (value == null) {
				value = supplier.getAsBoolean();
			}
			return value;
		}
	}

}
