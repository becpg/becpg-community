package fr.becpg.repo.product.data.productList;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.data.hierarchicalList.CompositeDataItem;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.repository.annotation.AlfMultiAssoc;
import fr.becpg.repo.repository.annotation.AlfProp;
import fr.becpg.repo.repository.annotation.AlfQname;
import fr.becpg.repo.repository.annotation.AlfSingleAssoc;
import fr.becpg.repo.repository.annotation.AlfType;
import fr.becpg.repo.repository.annotation.DataListIdentifierAttr;
import fr.becpg.repo.repository.annotation.InternalField;
import fr.becpg.repo.repository.model.AspectAwareDataItem;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.repository.model.ManualDataItem;
import fr.becpg.repo.repository.model.SimpleCharactDataItem;

/**
 * <p>PackMaterialListDataItem class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@AlfType
@AlfQname(qname = "pack:packMaterialList")
public class PackMaterialListDataItem extends BeCPGDataObject
		implements SimpleCharactDataItem, AspectAwareDataItem, ManualDataItem, CompositeDataItem<PackMaterialListDataItem> {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	private Double pmlPerc;
	private Double pmlWeight;
	private Double pmlRecycledPercentage;
	private Double pmlBioBasedPercentage;
	private Integer depthLevel;
	private PackMaterialListDataItem parent;
	private NodeRef pmlMaterial;
	private List<NodeRef> geoOrigins = new ArrayList<>();
	private PackagingLevel pkgLevel = PackagingLevel.Primary;
	private Boolean isManual = Boolean.FALSE;

	/** {@inheritDoc} */
	@Override
	public void setCharactNodeRef(NodeRef nodeRef) {
		this.pmlMaterial = nodeRef;
	}

	/** {@inheritDoc} */
	@Override
	public void setValue(Double value) {
		this.pmlWeight = value;
	}

	/** {@inheritDoc} */
	@Override
	@InternalField
	public NodeRef getCharactNodeRef() {
		return getPmlMaterial();
	}

	/** {@inheritDoc} */
	@Override
	public Double getValue() {
		return getPmlWeight();
	}

	/**
	 * <p>Getter for the field <code>isManual</code>.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	@AlfProp
	@InternalField
	@AlfQname(qname = "bcpg:isManualListItem")
	@Override
	public Boolean getIsManual() {
		return isManual != null ? isManual : Boolean.FALSE;
	}

	/**
	 * <p>Setter for the field <code>isManual</code>.</p>
	 *
	 * @param isManual a {@link java.lang.Boolean} object
	 */
	@Override
	public void setIsManual(Boolean isManual) {
		this.isManual = isManual;
	}

	/**
	 * <p>Getter for the field <code>pmlRecycledPercentage</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "pack:pmlRecycledPercentage")
	public Double getPmlRecycledPercentage() {
		return pmlRecycledPercentage;
	}

	/**
	 * <p>Setter for the field <code>pmlRecycledPercentage</code>.</p>
	 *
	 * @param pmlRecycledPercentage a {@link java.lang.Double} object
	 */
	public void setPmlRecycledPercentage(Double pmlRecycledPercentage) {
		this.pmlRecycledPercentage = pmlRecycledPercentage;
	}

	/**
	 * <p>Getter for the field <code>pmlBioBasedPercentage</code>.</p>
	 *
	 * @return the share of bio-based plastic incorporated in the material, in percent
	 */
	@AlfProp
	@AlfQname(qname = "pack:pmlBioBasedPercentage")
	public Double getPmlBioBasedPercentage() {
		return pmlBioBasedPercentage;
	}

	/**
	 * <p>Setter for the field <code>pmlBioBasedPercentage</code>.</p>
	 *
	 * @param pmlBioBasedPercentage the share of bio-based plastic incorporated in the material, in percent
	 */
	public void setPmlBioBasedPercentage(Double pmlBioBasedPercentage) {
		this.pmlBioBasedPercentage = pmlBioBasedPercentage;
	}

	/**
	 * The composite material this line is a component of, or {@code null} for a
	 * mono-material or for the composite itself.
	 *
	 * @return the parent line
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:parentLevel")
	@InternalField
	@Override
	public PackMaterialListDataItem getParent() {
		return parent;
	}

	/** {@inheritDoc} */
	@Override
	public void setParent(PackMaterialListDataItem parent) {
		this.parent = parent;
	}

	/** {@inheritDoc} */
	@AlfProp
	@AlfQname(qname = "bcpg:depthLevel")
	@InternalField
	@Override
	public Integer getDepthLevel() {
		return depthLevel;
	}

	/**
	 * <p>Setter for the field <code>depthLevel</code>.</p>
	 *
	 * @param depthLevel the depth of the line, 1 for a root line
	 */
	public void setDepthLevel(Integer depthLevel) {
		this.depthLevel = depthLevel;
	}

	/**
	 * <p>Getter for the field <code>pkgLevel</code>.</p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.constraints.PackagingLevel} object
	 */
	@AlfProp
	@AlfQname(qname = "pack:pmlLevel")
	public PackagingLevel getPkgLevel() {
		return pkgLevel;
	}

	/**
	 * <p>Setter for the field <code>pkgLevel</code>.</p>
	 *
	 * @param pkgLevel a {@link fr.becpg.repo.product.data.constraints.PackagingLevel} object
	 */
	public void setPkgLevel(PackagingLevel pkgLevel) {
		this.pkgLevel = pkgLevel;
	}

	/**
	 * <p>Getter for the field <code>pmlWeight</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@InternalField
	@AlfQname(qname = "pack:pmlWeight")
	public Double getPmlWeight() {
		return pmlWeight;
	}

	/**
	 * <p>Setter for the field <code>pmlWeight</code>.</p>
	 *
	 * @param pmlWeight a {@link java.lang.Double} object.
	 */
	public void setPmlWeight(Double pmlWeight) {
		this.pmlWeight = pmlWeight;
	}

	/**
	 * <p>Getter for the field <code>pmlPerc</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "pack:pmlPerc")
	public Double getPmlPerc() {
		return pmlPerc;
	}

	/**
	 * <p>Setter for the field <code>pmlPerc</code>.</p>
	 *
	 * @param pmlPerc a {@link java.lang.Double} object
	 */
	public void setPmlPerc(Double pmlPerc) {
		this.pmlPerc = pmlPerc;
	}

	/**
	 * <p>Getter for the field <code>pmlMaterial</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	@AlfSingleAssoc
	@InternalField
	@AlfQname(qname = "pack:pmlMaterial")
	@DataListIdentifierAttr
	public NodeRef getPmlMaterial() {
		return pmlMaterial;
	}

	/**
	 * <p>Setter for the field <code>pmlMaterial</code>.</p>
	 *
	 * @param pmlMaterial a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	public void setPmlMaterial(NodeRef pmlMaterial) {
		this.pmlMaterial = pmlMaterial;
	}

	/**
	 * <p>Getter for the field <code>geoOrigins</code>.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "pack:pmlGeoOrigin")
	public List<NodeRef> getGeoOrigins() {
		return geoOrigins;
	}

	/**
	 * <p>Setter for the field <code>geoOrigins</code>.</p>
	 *
	 * @param geoOrigins a {@link java.util.List} object
	 */
	public void setGeoOrigins(List<NodeRef> geoOrigins) {
		this.geoOrigins = geoOrigins;
	}

	/**
	 * <p>Constructor for PackMaterialListDataItem.</p>
	 */
	public PackMaterialListDataItem() {
		super();
	}

	/**
	 * <p>build.</p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public static PackMaterialListDataItem build() {
		return new PackMaterialListDataItem();
	}

	/**
	 * <p>withMaterial.</p>
	 *
	 * @param pmlMaterial a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withMaterial(NodeRef pmlMaterial) {
		this.pmlMaterial = pmlMaterial;
		return this;
	}

	/**
	 * <p>withWeight.</p>
	 *
	 * @param pmlWeight a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withWeight(Double pmlWeight) {
		this.pmlWeight = pmlWeight;
		return this;
	}

	/**
	 * <p>withPerc.</p>
	 *
	 * @param pmlPerc a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withPerc(Double pmlPerc) {
		this.pmlPerc = pmlPerc;
		return this;
	}

	/**
	 * <p>withRecycledPerc.</p>
	 *
	 * @param pmlRecycledPercentage a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withRecycledPerc(Double pmlRecycledPercentage) {
		this.pmlRecycledPercentage = pmlRecycledPercentage;
		return this;
	}

	/**
	 * <p>withBioBasedPerc.</p>
	 *
	 * @param pmlBioBasedPercentage the share of bio-based plastic, in percent
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withBioBasedPerc(Double pmlBioBasedPercentage) {
		this.pmlBioBasedPercentage = pmlBioBasedPercentage;
		return this;
	}

	/**
	 * Declares the line as a component of a composite material.
	 *
	 * @param parent the composite line
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withParent(PackMaterialListDataItem parent) {
		setParent(parent);
		setDepthLevel(parent == null ? 1 : depthOf(parent) + 1);
		return this;
	}

	private static int depthOf(PackMaterialListDataItem packMaterial) {
		return packMaterial.getDepthLevel() != null ? packMaterial.getDepthLevel() : 1;
	}

	/**
	 * <p>withPkgLevel.</p>
	 *
	 * @param pkgLevel a {@link fr.becpg.repo.product.data.constraints.PackagingLevel} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withPkgLevel(PackagingLevel pkgLevel) {
		this.pkgLevel = pkgLevel;
		return this;
	}

	/**
	 * <p>withGeoOrigins.</p>
	 *
	 * @param geoOrigins a {@link java.util.List} object
	 * @return a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem withGeoOrigins(List<NodeRef> geoOrigins) {
		this.geoOrigins = new ArrayList<>(geoOrigins);
		return this;
	}


	/**
	 * <p>Constructor for PackMaterialListDataItem.</p>
	 *
	 * @param o a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 */
	public PackMaterialListDataItem(PackMaterialListDataItem o) {
		super(o);
		this.pmlMaterial = o.pmlMaterial;
		this.pmlPerc = o.pmlPerc;
		this.pmlWeight = o.pmlWeight;
		this.pkgLevel = o.pkgLevel;
		this.pmlRecycledPercentage = o.pmlRecycledPercentage;
		this.pmlBioBasedPercentage = o.pmlBioBasedPercentage;
		this.depthLevel = o.depthLevel;
		this.parent = o.parent;
		this.isManual = o.isManual;
		this.geoOrigins = new ArrayList<>(o.geoOrigins);
	}

	/** {@inheritDoc} */
	@Override
	public PackMaterialListDataItem copy() {
		PackMaterialListDataItem ret = new PackMaterialListDataItem(this);
		ret.setName(null);
		ret.setNodeRef(null);
		ret.setParentNodeRef(null);
		return ret;
	}

	/** {@inheritDoc} */
	@Override
	public int hashCode() {
		final int prime = 31;
		int result = super.hashCode();
		result = prime * result + Objects.hash(geoOrigins, isManual, pkgLevel, pmlMaterial, pmlPerc, pmlRecycledPercentage, pmlBioBasedPercentage, depthLevel,
				parent != null ? parent.getNodeRef() : null, pmlWeight);
		return result;
	}

	/** {@inheritDoc} */
	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (!super.equals(obj))
			return false;
		if (getClass() != obj.getClass())
			return false;
		PackMaterialListDataItem other = (PackMaterialListDataItem) obj;
		return Objects.equals(geoOrigins, other.geoOrigins) && Objects.equals(isManual, other.isManual) && pkgLevel == other.pkgLevel
				&& Objects.equals(pmlMaterial, other.pmlMaterial)
				&& Objects.equals(pmlPerc, other.pmlPerc) && Objects.equals(pmlRecycledPercentage, other.pmlRecycledPercentage)
				&& Objects.equals(pmlBioBasedPercentage, other.pmlBioBasedPercentage) && Objects.equals(depthLevel, other.depthLevel)
				&& Objects.equals(parent, other.parent)
				&& Objects.equals(pmlWeight, other.pmlWeight);
	}

	/** {@inheritDoc} */
	@Override
	public String toString() {
		return "PackMaterialListDataItem [pmlWeight=" + pmlWeight + ", pmlMaterial=" + pmlMaterial + "]";
	}

}
