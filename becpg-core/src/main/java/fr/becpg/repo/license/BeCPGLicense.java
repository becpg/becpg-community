package fr.becpg.repo.license;

import java.util.Objects;

/**
 * The quotas granted by a beCPG license file. A negative quota means unlimited for a named or a module license;
 * the module quotas are zero, module disabled, unless a version 2 license file sets them.
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class BeCPGLicense {

	/** Version of a license file that carries no module quota. */
	public static final int VERSION_1 = 1;

	/** Version of a license file that carries the OLAP, AI and regulatory module quotas. */
	public static final int VERSION_2 = 2;

	String licenseName = "beCPG OO License";
	long allowedConcurrentRead = -1L;
	long allowedConcurrentWrite = -1L;
	long allowedConcurrentSupplier = -1L;
	long allowedNamedWrite = -1L;
	long allowedNamedRead = -1L;
	int licenseVersion = VERSION_1;
	long allowedOlapNamed = 0L;
	long allowedAiNamed = 0L;
	long allowedRegulatoryNamed = 0L;
	boolean installed = false;

	/**
	 * <p>Constructor for BeCPGLicense.</p>
	 *
	 * @param licenseName a {@link java.lang.String} object.
	 * @param allowedConcurrentRead a long.
	 * @param allowedConcurrentWrite a long.
	 * @param allowedConcurrentSupplier a long.
	 * @param allowedNamedWrite a long.
	 * @param allowedNamedRead a long.
	 */
	public BeCPGLicense(String licenseName, long allowedConcurrentRead, long allowedConcurrentWrite, long allowedConcurrentSupplier,
			long allowedNamedWrite, long allowedNamedRead) {
		super();
		this.licenseName = licenseName;
		this.allowedConcurrentRead = allowedConcurrentRead;
		this.allowedConcurrentWrite = allowedConcurrentWrite;
		this.allowedConcurrentSupplier = allowedConcurrentSupplier;
		this.allowedNamedWrite = allowedNamedWrite;
		this.allowedNamedRead = allowedNamedRead;
	}

	/**
	 * Builds the license of an instance without any license file: unlimited user quotas, modules disabled.
	 */
	public BeCPGLicense() {
		super();
	}

	/**
	 * Turns this license into a version 2 license carrying the module quotas.
	 *
	 * @param olapNamed the number of named OLAP users, 0 to disable the module, negative for unlimited
	 * @param aiNamed the number of named AI users, 0 to disable the module, negative for unlimited
	 * @param regulatoryNamed the number of named regulatory users, 0 to disable the module, negative for unlimited
	 * @return this license
	 */
	public BeCPGLicense withModules(long olapNamed, long aiNamed, long regulatoryNamed) {
		this.licenseVersion = VERSION_2;
		this.allowedOlapNamed = olapNamed;
		this.allowedAiNamed = aiNamed;
		this.allowedRegulatoryNamed = regulatoryNamed;
		return this;
	}

	/** {@inheritDoc} */
	@Override
	public int hashCode() {
		return Objects.hash(licenseName, allowedConcurrentRead, allowedConcurrentWrite, allowedConcurrentSupplier, allowedNamedWrite,
				allowedNamedRead, licenseVersion, allowedOlapNamed, allowedAiNamed, allowedRegulatoryNamed, installed);
	}

	/** {@inheritDoc} */
	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if ((obj == null) || (getClass() != obj.getClass())) {
			return false;
		}
		BeCPGLicense other = (BeCPGLicense) obj;
		return hasSameUserQuotas(other) && hasSameModuleQuotas(other) && Objects.equals(licenseName, other.licenseName)
				&& (installed == other.installed);
	}

	private boolean hasSameUserQuotas(BeCPGLicense other) {
		return (allowedConcurrentRead == other.allowedConcurrentRead) && (allowedConcurrentWrite == other.allowedConcurrentWrite)
				&& (allowedConcurrentSupplier == other.allowedConcurrentSupplier) && (allowedNamedWrite == other.allowedNamedWrite)
				&& (allowedNamedRead == other.allowedNamedRead);
	}

	private boolean hasSameModuleQuotas(BeCPGLicense other) {
		return (licenseVersion == other.licenseVersion) && (allowedOlapNamed == other.allowedOlapNamed)
				&& (allowedAiNamed == other.allowedAiNamed) && (allowedRegulatoryNamed == other.allowedRegulatoryNamed);
	}

	/** {@inheritDoc} */
	@Override
	public String toString() {
		return "License [licenseName=" + licenseName + ", licenseVersion=" + licenseVersion + ", allowedConcurrentRead=" + allowedConcurrentRead
				+ ", allowedConcurrentWrite=" + allowedConcurrentWrite + ", allowedConcurrentSupplier=" + allowedConcurrentSupplier
				+ ", allowedNamedWrite=" + allowedNamedWrite + ", allowedNamedRead=" + allowedNamedRead + ", allowedOlapNamed="
				+ allowedOlapNamed + ", allowedAiNamed=" + allowedAiNamed + ", allowedRegulatoryNamed=" + allowedRegulatoryNamed + "]";
	}

}
