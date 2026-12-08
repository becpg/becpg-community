/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG. 
 *  
 * This file is part of beCPG 
 *  
 * beCPG is free software: you can redistribute it and/or modify 
 * it under the terms of the GNU Lesser General Public License as published by 
 * the Free Software Foundation, either version 3 of the License, or 
 * (at your option) any later version. 
 *  
 * beCPG is distributed in the hope that it will be useful, 
 * but WITHOUT ANY WARRANTY; without even the implied warranty of 
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 * GNU Lesser General Public License for more details. 
 *  
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.product.data.productList;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.data.hierarchicalList.CompositeDataItem;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.IngListFlag;
import fr.becpg.repo.repository.annotation.AlfMlText;
import fr.becpg.repo.repository.annotation.AlfMultiAssoc;
import fr.becpg.repo.repository.annotation.AlfProp;
import fr.becpg.repo.repository.annotation.AlfQname;
import fr.becpg.repo.repository.annotation.AlfSingleAssoc;
import fr.becpg.repo.repository.annotation.AlfType;
import fr.becpg.repo.repository.annotation.DataListIdentifierAttr;
import fr.becpg.repo.repository.annotation.InternalField;
import fr.becpg.repo.repository.annotation.MultiLevelDataList;
import fr.becpg.repo.repository.model.AbstractManualDataItem;
import fr.becpg.repo.repository.model.AspectAwareDataItem;
import fr.becpg.repo.repository.model.SimpleCharactDataItem;

/**
 * <p>IngListDataItem class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@AlfType
@AlfQname(qname = "bcpg:ingList")
@MultiLevelDataList
public class IngListDataItem extends AbstractManualDataItem
		implements SimpleCharactDataItem, AspectAwareDataItem, CompositeDataItem<IngListDataItem> {

	/**
	 * 
	 */
	private static final long serialVersionUID = -2710240943326822672L;

	private Double qtyPerc = null;
	
	private Double qtyPerc1 = null;

	private Double qtyPerc2 = null;

	private Double qtyPerc3 = null;
	
	private Double qtyPerc4 = null;
	
	private Double qtyPerc5 = null;

	private Double qtyPercWithYield = null;

	private Double qtyPercWithSecondaryYield = null;

	private Double volumeQtyPerc = null;

	private List<NodeRef> geoOrigin = new ArrayList<>();

	private List<NodeRef> geoTransfo = new ArrayList<>();

	private List<NodeRef> bioOrigin = new ArrayList<>();

	private List<NodeRef> claims = new ArrayList<>();

	private List<NodeRef> ingTypes = new ArrayList<>();

	private List<String> flags = new ArrayList<>();

	private NodeRef ing;

	private Integer depthLevel;

	private IngListDataItem parent;

	private Double mini;

	private Double maxi;
	
	private MLText comments;

	private DeclarationType declType = DeclarationType.Detail;

	private Double reconstitutionRate;

	private Integer reconstitutionPriority;

	private NodeRef diluentRef;

	private NodeRef targetReconstitutionRef;

	/**
	 * <p>Getter for the field <code>qtyPerc</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc")
	public Double getQtyPerc() {
		return qtyPerc;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc</code>.</p>
	 *
	 * @param qtyPerc a {@link java.lang.Double} object.
	 */
	public void setQtyPerc(Double qtyPerc) {
		this.qtyPerc = qtyPerc;
	}
	
	
	
	/**
	 * <p>Getter for the field <code>qtyPerc1</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc1")
	public Double getQtyPerc1() {
		return qtyPerc1;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc1</code>.</p>
	 *
	 * @param qtyPerc1 a {@link java.lang.Double} object
	 */
	public void setQtyPerc1(Double qtyPerc1) {
		this.qtyPerc1 = qtyPerc1;
	}

	/**
	 * <p>Getter for the field <code>qtyPerc2</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc2")
	public Double getQtyPerc2() {
		return qtyPerc2;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc2</code>.</p>
	 *
	 * @param qtyPerc2 a {@link java.lang.Double} object
	 */
	public void setQtyPerc2(Double qtyPerc2) {
		this.qtyPerc2 = qtyPerc2;
	}

	/**
	 * <p>Getter for the field <code>qtyPerc3</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc3")
	public Double getQtyPerc3() {
		return qtyPerc3;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc3</code>.</p>
	 *
	 * @param qtyPerc3 a {@link java.lang.Double} object
	 */
	public void setQtyPerc3(Double qtyPerc3) {
		this.qtyPerc3 = qtyPerc3;
	}

	/**
	 * <p>Getter for the field <code>qtyPerc4</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc4")
	public Double getQtyPerc4() {
		return qtyPerc4;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc4</code>.</p>
	 *
	 * @param qtyPerc4 a {@link java.lang.Double} object
	 */
	public void setQtyPerc4(Double qtyPerc4) {
		this.qtyPerc4 = qtyPerc4;
	}
	
	/**
	 * <p>Getter for the field <code>qtyPerc5</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPerc5")
	public Double getQtyPerc5() {
		return qtyPerc5;
	}

	/**
	 * <p>Setter for the field <code>qtyPerc5</code>.</p>
	 *
	 * @param qtyPerc5 a {@link java.lang.Double} object
	 */
	public void setQtyPerc5(Double qtyPerc5) {
		this.qtyPerc5 = qtyPerc5;
	}

	/**
	 * <p>Getter for the field <code>qtyPercWithYield</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPercWithYield")
	public Double getQtyPercWithYield() {
		return qtyPercWithYield;
	}

	/**
	 * <p>Setter for the field <code>qtyPercWithYield</code>.</p>
	 *
	 * @param qtyPercWithYield a {@link java.lang.Double} object
	 */
	public void setQtyPercWithYield(Double qtyPercWithYield) {
		this.qtyPercWithYield = qtyPercWithYield;
	}

	/**
	 * <p>Getter for the field <code>qtyPercWithSecondaryYield</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyPercWithSecondaryYield")
	public Double getQtyPercWithSecondaryYield() {
		return qtyPercWithSecondaryYield;
	}

	/**
	 * <p>Setter for the field <code>qtyPercWithSecondaryYield</code>.</p>
	 *
	 * @param qtyPercWithSecondaryYield a {@link java.lang.Double} object
	 */
	public void setQtyPercWithSecondaryYield(Double qtyPercWithSecondaryYield) {
		this.qtyPercWithSecondaryYield = qtyPercWithSecondaryYield;
	}

	/**
	 * <p>Getter for the field <code>mini</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyMini")
	public Double getMini() {
		return mini;
	}

	/**
	 * <p>Setter for the field <code>mini</code>.</p>
	 *
	 * @param mini a {@link java.lang.Double} object.
	 */
	public void setMini(Double mini) {
		this.mini = mini;
	}

	/**
	 * <p>Getter for the field <code>maxi</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListQtyMaxi")
	public Double getMaxi() {
		return maxi;
	}

	/**
	 * <p>Setter for the field <code>maxi</code>.</p>
	 *
	 * @param maxi a {@link java.lang.Double} object.
	 */
	public void setMaxi(Double maxi) {
		this.maxi = maxi;
	}

	/**
	 * <p>Getter for the field <code>volumeQtyPerc</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListVolumeQtyPerc")
	public Double getVolumeQtyPerc() {
		return volumeQtyPerc;
	}

	/**
	 * <p>Setter for the field <code>volumeQtyPerc</code>.</p>
	 *
	 * @param volumeQtyPerc a {@link java.lang.Double} object.
	 */
	public void setVolumeQtyPerc(Double volumeQtyPerc) {
		this.volumeQtyPerc = volumeQtyPerc;
	}

	/**
	 * <p>Getter for the field <code>geoOrigin</code>.</p>
	 *
	 * @return a {@link java.util.List} object.
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "bcpg:ingListGeoOrigin")
	public List<NodeRef> getGeoOrigin() {
		return geoOrigin;
	}

	/**
	 * <p>Setter for the field <code>geoOrigin</code>.</p>
	 *
	 * @param geoOrigin a {@link java.util.List} object.
	 */
	public void setGeoOrigin(List<NodeRef> geoOrigin) {
		this.geoOrigin = geoOrigin;
	}

	/**
	 * <p>Getter for the field <code>geoTransfo</code>.</p>
	 *
	 * @return a {@link java.util.List} object.
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "bcpg:ingListGeoTransfo")
	public List<NodeRef> getGeoTransfo() {
		return geoTransfo;
	}

	/**
	 * <p>Setter for the field <code>geoTransfo</code>.</p>
	 *
	 * @param geoTransfo a {@link java.util.List} object.
	 */
	public void setGeoTransfo(List<NodeRef> geoTransfo) {
		this.geoTransfo = geoTransfo;
	}

	/**
	 * <p>Getter for the field <code>bioOrigin</code>.</p>
	 *
	 * @return a {@link java.util.List} object.
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "bcpg:ingListBioOrigin")
	public List<NodeRef> getBioOrigin() {
		return bioOrigin;
	}

	/**
	 * <p>Setter for the field <code>bioOrigin</code>.</p>
	 *
	 * @param bioOrigin a {@link java.util.List} object.
	 */
	public void setBioOrigin(List<NodeRef> bioOrigin) {
		this.bioOrigin = bioOrigin;
	}

	/**
	 * <p>Getter for the field <code>claims</code>.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "bcpg:ingListClaims")
	public List<NodeRef> getClaims() {
		return claims;
	}

	/**
	 * <p>Setter for the field <code>claims</code>.</p>
	 *
	 * @param claims a {@link java.util.List} object
	 */
	public void setClaims(List<NodeRef> claims) {
		this.claims = claims;
	}

	/**
	 * <p>Getter for the field <code>ingTypes</code>.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListIngTypes")
	public List<NodeRef> getIngTypes() {
		return ingTypes;
	}

	/**
	 * <p>Setter for the field <code>ingTypes</code>.</p>
	 *
	 * @param ingTypes a {@link java.util.List} object
	 */
	public void setIngTypes(List<NodeRef> ingTypes) {
		this.ingTypes = ingTypes;
	}

	/**
	 * <p>Getter for the field <code>flags</code>.</p>
	 *
	 * @return the flag codes of the line, see {@link IngListFlag}
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListFlags")
	public List<String> getFlags() {
		return flags;
	}

	/**
	 * <p>Setter for the field <code>flags</code>, stored without duplicates in a stable order.</p>
	 *
	 * @param flags the flag codes of the line, see {@link IngListFlag}
	 */
	public void setFlags(List<String> flags) {
		this.flags = IngListFlag.normalize(flags);
	}

	/**
	 * <p>Tells whether the line carries a flag.</p>
	 *
	 * @param flag the flag to look for
	 * @return true when the line carries the flag
	 */
	public boolean hasFlag(IngListFlag flag) {
		return flags.contains(flag.name());
	}

	/**
	 * <p>Adds or removes a flag.</p>
	 *
	 * @param flag the flag to change
	 * @param enabled true to add the flag, false to remove it
	 */
	public void setFlag(IngListFlag flag, boolean enabled) {
		List<String> updatedFlags = new ArrayList<>(flags);
		updatedFlags.remove(flag.name());
		if (enabled) {
			updatedFlags.add(flag.name());
		}
		setFlags(updatedFlags);
	}

	/**
	 * <p>Tells whether the line carries the GMO flag.</p>
	 *
	 * @return true when the line is made from genetically modified organisms
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListIsGMO")
	public Boolean getIsGMO() {
		return hasFlag(IngListFlag.GMO);
	}

	/**
	 * <p>Adds or removes the GMO flag.</p>
	 *
	 * @param isGMO true to mark the line as made from genetically modified organisms, false to unmark it, null to leave it unchanged
	 */
	public void setIsGMO(Boolean isGMO) {
		if (isGMO == null) {
			return;
		}
		setFlag(IngListFlag.GMO, isGMO);
	}

	/**
	 * <p>Tells whether the line carries the PROCESSING_AID flag.</p>
	 *
	 * @return true when the line is a processing aid
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListIsProcessingAid")
	public Boolean getIsProcessingAid() {
		return hasFlag(IngListFlag.PROCESSING_AID);
	}

	/**
	 * <p>Adds or removes the PROCESSING_AID flag.</p>
	 *
	 * @param isProcessingAid true to mark the line as a processing aid, false to unmark it, null to leave it unchanged
	 */
	public void setIsProcessingAid(Boolean isProcessingAid) {
		if (isProcessingAid == null) {
			return;
		}
		setFlag(IngListFlag.PROCESSING_AID, isProcessingAid);
	}

	/**
	 * <p>Tells whether the line carries the SUPPORT flag.</p>
	 *
	 * @return true when the line is a carrier brought by its parent ingredient
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListIsSupport")
	public Boolean getIsSupport() {
		return hasFlag(IngListFlag.SUPPORT);
	}

	/**
	 * <p>Adds or removes the SUPPORT flag.</p>
	 *
	 * @param isSupport true to mark the line as a carrier brought by its parent ingredient, false to unmark it, null to leave it unchanged
	 */
	public void setIsSupport(Boolean isSupport) {
		if (isSupport == null) {
			return;
		}
		setFlag(IngListFlag.SUPPORT, isSupport);
	}

	/**
	 * <p>Tells whether the line carries the IMPURITY flag.</p>
	 *
	 * @return true when the line is an impurity brought by its parent ingredient
	 */
	public Boolean getIsImpurity() {
		return hasFlag(IngListFlag.IMPURITY);
	}

	/**
	 * <p>Adds or removes the IMPURITY flag.</p>
	 *
	 * @param isImpurity true to mark the line as an impurity brought by its parent ingredient, false to unmark it, null to leave it unchanged
	 */
	public void setIsImpurity(Boolean isImpurity) {
		if (isImpurity == null) {
			return;
		}
		setFlag(IngListFlag.IMPURITY, isImpurity);
	}

	/**
	 * <p>Tells whether the line carries the NANO flag.</p>
	 *
	 * @return true when the line is used in nanomaterial form
	 */
	public Boolean getIsNano() {
		return hasFlag(IngListFlag.NANO);
	}

	/**
	 * <p>Adds or removes the NANO flag.</p>
	 *
	 * @param isNano true to mark the line as used in nanomaterial form, false to unmark it, null to leave it unchanged
	 */
	public void setIsNano(Boolean isNano) {
		if (isNano == null) {
			return;
		}
		setFlag(IngListFlag.NANO, isNano);
	}

	/**
	 * <p>Tells whether the line carries the IONIZED flag.</p>
	 *
	 * @return true when the line is ionized
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListIsIonized")
	public Boolean getIsIonized() {
		return hasFlag(IngListFlag.IONIZED);
	}

	/**
	 * <p>Adds or removes the IONIZED flag.</p>
	 *
	 * @param isIonized true to mark the line as ionized, false to unmark it, null to leave it unchanged
	 */
	public void setIsIonized(Boolean isIonized) {
		if (isIonized == null) {
			return;
		}
		setFlag(IngListFlag.IONIZED, isIonized);
	}

	/**
	 * <p>Getter for the field <code>ing</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	@AlfSingleAssoc
	@DataListIdentifierAttr
	@AlfQname(qname = "bcpg:ingListIng")
	@InternalField
	public NodeRef getIng() {
		return ing;
	}

	/**
	 * <p>Setter for the field <code>ing</code>.</p>
	 *
	 * @param ing a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	public void setIng(NodeRef ing) {
		this.ing = ing;
	}
	
	/**
	 * <p>Getter for the field <code>comments</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.MLText} object
	 */
	@AlfMlText
	@AlfProp
	@AlfQname(qname = "bcpg:ingListComments")
	public MLText getComments() {
		return comments;
	}

	/**
	 * <p>Setter for the field <code>comments</code>.</p>
	 *
	 * @param comments a {@link org.alfresco.service.cmr.repository.MLText} object
	 */
	public void setComments(MLText comments) {
		this.comments = comments;
	}

	/**
	 * <p>
	 * Getter for the field <code>declType</code>.
	 * </p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.constraints.DeclarationType}
	 *         object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingListDeclType")
	public DeclarationType getDeclType() {
		return declType;
	}

	/**
	 * <p>
	 * Setter for the field <code>declType</code>.
	 * </p>
	 *
	 * @param declType
	 *            a
	 *            {@link fr.becpg.repo.product.data.constraints.DeclarationType}
	 *            object.
	 */
	public void setDeclType(DeclarationType declType) {
		if (declType == null) {
			declType = DeclarationType.Detail;
		}

		this.declType = declType;
	}

	
	
	/**
	 * <p>Getter for the field <code>reconstitutionRate</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:reconstitutionRate")
	public Double getReconstitutionRate() {
		return reconstitutionRate;
	}

	/**
	 * <p>Setter for the field <code>reconstitutionRate</code>.</p>
	 *
	 * @param reconstitutionRate a {@link java.lang.Double} object.
	 */
	public void setReconstitutionRate(Double reconstitutionRate) {
		this.reconstitutionRate = reconstitutionRate;
	}

	/**
	 * <p>Getter for the field <code>reconstitutionPriority</code>.</p>
	 *
	 * @return a {@link java.lang.Integer} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:reconstitutionPriority")
	public Integer getReconstitutionPriority() {
		return reconstitutionPriority;
	}

	/**
	 * <p>Setter for the field <code>reconstitutionPriority</code>.</p>
	 *
	 * @param reconstitutionPriority a {@link java.lang.Integer} object.
	 */
	public void setReconstitutionPriority(Integer reconstitutionPriority) {
		this.reconstitutionPriority = reconstitutionPriority;
	}

	/**
	 * <p>Getter for the field <code>diluentRef</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	@AlfSingleAssoc
	@AlfQname(qname = "bcpg:diluentRef")
	public NodeRef getDiluentRef() {
		return diluentRef;
	}

	/**
	 * <p>Setter for the field <code>diluentRef</code>.</p>
	 *
	 * @param diluentRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	public void setDiluentRef(NodeRef diluentRef) {
		this.diluentRef = diluentRef;
	}

	/**
	 * <p>Getter for the field <code>targetReconstitutionRef</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	@AlfSingleAssoc
	@AlfQname(qname = "bcpg:targetReconstitutionRef")
	public NodeRef getTargetReconstitutionRef() {
		return targetReconstitutionRef;
	}

	/**
	 * <p>Setter for the field <code>targetReconstitutionRef</code>.</p>
	 *
	 * @param targetReconstitutionRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	public void setTargetReconstitutionRef(NodeRef targetReconstitutionRef) {
		this.targetReconstitutionRef = targetReconstitutionRef;
	}

	//////////////////////////////
	


	/** {@inheritDoc} */
	@Override
	@InternalField
	public NodeRef getCharactNodeRef() {
		return getIng();
	}

	/** {@inheritDoc} */
	@Override
	public Double getValue() {
		return getQtyPerc();
	}

	/** {@inheritDoc} */
	@Override
	public void setCharactNodeRef(NodeRef nodeRef) {
		setIng(nodeRef);

	}

	/** {@inheritDoc} */
	@Override
	public void setValue(Double value) {
		setQtyPerc(value);

	}

	/** {@inheritDoc} */
	@Override
	@AlfProp
	@InternalField
	@AlfQname(qname = "bcpg:depthLevel")
	public Integer getDepthLevel() {
		return depthLevel;
	}

	/**
	 * <p>Setter for the field <code>depthLevel</code>.</p>
	 *
	 * @param depthLevel a {@link java.lang.Integer} object.
	 */
	public void setDepthLevel(Integer depthLevel) {
		this.depthLevel = depthLevel;
	}

	/** {@inheritDoc} */
	@Override
	@AlfProp
	@InternalField
	@AlfQname(qname = "bcpg:parentLevel")
	public IngListDataItem getParent() {
		return this.parent;
	}

	/** {@inheritDoc} */
	@Override
	public void setParent(IngListDataItem parent) {
		this.parent = parent;
	}

	/**
	 * Instantiates a new ing list data item.
	 */
	public IngListDataItem() {
		super();
	}
	
	/**
	 * <p>build.</p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	public static IngListDataItem build() {
		return new IngListDataItem();
	}

	/**
	 * <p>withIngredient.</p>
	 *
	 * @param ing a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	public IngListDataItem withIngredient(NodeRef ing) {
		this.ing = ing;
		return this;
	}

	/**
	 * <p>withQtyPerc.</p>
	 *
	 * @param qtyPerc a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	public IngListDataItem withQtyPerc(Double qtyPerc) {
		this.qtyPerc = qtyPerc;
		return this;
	}
	
	/**
	 * <p>withGeoOrigin.</p>
	 *
	 * @param geoOrigin a {@link java.util.List} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withGeoOrigin(List<NodeRef> geoOrigin) {
		this.geoOrigin = geoOrigin;
		return this;
	}
	
	/**
	 * <p>withGeoTransfo.</p>
	 *
	 * @param geoTransfo a {@link java.util.List} of {@link org.alfresco.service.cmr.repository.NodeRef} objects
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object for method chaining
	 * @since 23.4.2.22
	 */
	public IngListDataItem withGeoTransfo(List<NodeRef> geoTransfo) {
		this.geoTransfo = geoTransfo;
		return this;
	}

	/**
	 * <p>withIngTypes.</p>
	 *
	 * @param ingTypes a {@link java.util.List} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	public IngListDataItem withIngTypes(List<NodeRef> ingTypes) {
		this.ingTypes = ingTypes;
		return this;
	}
	
	/**
	 * <p>withBioOrigin.</p>
	 *
	 * @param bioOrigin a {@link java.util.List} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withBioOrigin(List<NodeRef> bioOrigin) {
		this.bioOrigin = bioOrigin;
		return this;
	}
	
	/**
	 * <p>withIsGMO.</p>
	 *
	 * @param isGMO a {@link java.lang.Boolean} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withIsGMO(Boolean isGMO) {
		setIsGMO(isGMO);
		return this;
	}
	
	/**
	 * <p>withIsIonized.</p>
	 *
	 * @param isIonized a {@link java.lang.Boolean} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withIsIonized(Boolean isIonized) {
		setIsIonized(isIonized);
		return this;
	}
	
	/**
	 * <p>withIsProcessingAid.</p>
	 *
	 * @param isProcessingAid a {@link java.lang.Boolean} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withIsProcessingAid(Boolean isProcessingAid) {
		setIsProcessingAid(isProcessingAid);
		return this;
	}
	
	/**
	 * <p>withIsManual.</p>
	 *
	 * @param isManual a {@link java.lang.Boolean} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withIsManual(Boolean isManual) {
		setIsManual(isManual);
		return this;
	}
	
	/**
	 * <p>withMini.</p>
	 *
	 * @param mini a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withMini(Double mini) {
		this.mini = mini;
		return this;
	}
	
	/**
	 * <p>withMaxi.</p>
	 *
	 * @param maxi a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withMaxi(Double maxi) {
		this.maxi = maxi;
		return this;
	}
	

	/**
	 * <p>withParent.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @since 23.4.2.22
	 */
	public IngListDataItem withParent(IngListDataItem parent) {
		this.parent = parent;
		return this;
	}

	/**
	 * Copy contructor
	 *
	 * @param i a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object.
	 */
	public IngListDataItem(IngListDataItem i) {
		super(i);
		this.qtyPerc = i.qtyPerc;
		this.qtyPerc1 = i.qtyPerc1;
		this.qtyPerc2 = i.qtyPerc2;
		this.qtyPerc3 = i.qtyPerc3;
		this.qtyPerc4 = i.qtyPerc4;
		this.qtyPerc5 = i.qtyPerc5;
		this.qtyPercWithYield = i.qtyPercWithYield;
		this.qtyPercWithSecondaryYield = i.qtyPercWithSecondaryYield;
		this.volumeQtyPerc = i.volumeQtyPerc;
		this.geoOrigin = i.geoOrigin != null ? new ArrayList<>(i.geoOrigin) : null;
		this.geoTransfo = i.geoTransfo != null ? new ArrayList<>(i.geoTransfo) : null;
		this.bioOrigin = i.bioOrigin != null ? new ArrayList<>(i.bioOrigin) : null;
		this.claims = i.claims != null ? new ArrayList<>(i.claims) : null;
		this.ingTypes = i.ingTypes != null ? new ArrayList<>(i.ingTypes) : null;
		this.flags = new ArrayList<>(i.flags);
		this.ing = i.ing;
		this.depthLevel = i.depthLevel;
		this.parent = i.parent;
		this.mini = i.mini;
		this.maxi = i.maxi;
		this.declType = i.declType;
		this.comments = i.comments;
		this.reconstitutionRate = i.reconstitutionRate;
		this.reconstitutionPriority = i.reconstitutionPriority;
		this.diluentRef = i.diluentRef;
		this.targetReconstitutionRef = i.targetReconstitutionRef;
	}

	/** {@inheritDoc} */
	@Override
	public IngListDataItem copy() {
		IngListDataItem ret = new IngListDataItem(this);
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
		result = prime * result + Objects.hash(bioOrigin, claims, declType, depthLevel, geoOrigin, geoTransfo, ing, ingTypes, flags, maxi, mini, parentIdentity(), qtyPerc, qtyPerc1, qtyPerc2, qtyPerc3, qtyPerc4, qtyPerc5, qtyPercWithSecondaryYield, qtyPercWithYield,
				volumeQtyPerc, reconstitutionRate, reconstitutionPriority, diluentRef, targetReconstitutionRef);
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
		IngListDataItem other = (IngListDataItem) obj;
		return Objects.equals(bioOrigin, other.bioOrigin) && Objects.equals(claims, other.claims) && declType == other.declType
				&& Objects.equals(depthLevel, other.depthLevel) && Objects.equals(geoOrigin, other.geoOrigin)
				&& Objects.equals(geoTransfo, other.geoTransfo) && Objects.equals(ing, other.ing) && Objects.equals(ingTypes, other.ingTypes)
				&& Objects.equals(flags, other.flags) && Objects.equals(maxi, other.maxi) && Objects.equals(mini, other.mini)
				&& Objects.equals(parentIdentity(), other.parentIdentity()) && Objects.equals(qtyPerc, other.qtyPerc) && Objects.equals(qtyPerc1, other.qtyPerc1)
				&& Objects.equals(qtyPerc2, other.qtyPerc2) && Objects.equals(qtyPerc3, other.qtyPerc3) && Objects.equals(qtyPerc4, other.qtyPerc4)
				&& Objects.equals(qtyPerc5, other.qtyPerc5)
				&& Objects.equals(qtyPercWithSecondaryYield, other.qtyPercWithSecondaryYield)
				&& Objects.equals(comments, other.comments)
				&& Objects.equals(qtyPercWithYield, other.qtyPercWithYield) && Objects.equals(volumeQtyPerc, other.volumeQtyPerc)
				&& Objects.equals(reconstitutionRate, other.reconstitutionRate)
				&& Objects.equals(reconstitutionPriority, other.reconstitutionPriority)
				&& Objects.equals(diluentRef, other.diluentRef)
				&& Objects.equals(targetReconstitutionRef, other.targetReconstitutionRef);
	}

	/** {@inheritDoc} */
	@Override
	public String toString() {
		return "IngListDataItem [qtyPerc=" + qtyPerc + ", qtyPerc1=" + qtyPerc1 + ", qtyPerc2=" + qtyPerc2 + ", qtyPerc3=" + qtyPerc3 + ", qtyPerc4="
				+ qtyPerc4 + ", qtyPercWithYield=" + qtyPercWithYield + ", qtyPercWithSecondaryYield=" + qtyPercWithSecondaryYield
				+ ", volumeQtyPerc=" + volumeQtyPerc + ", geoOrigin=" + geoOrigin + ", geoTransfo=" + geoTransfo + ", bioOrigin=" + bioOrigin
				+ ", claims=" + claims + ", ingTypes=" + ingTypes + ", flags=" + flags + ", ing=" + ing + ", depthLevel=" + depthLevel + ", parent=" + parentLabel() + ", mini=" + mini + ", maxi=" + maxi
				+ ", declType=" + declType + "]";
	}

	/**
	 * Identity of the parent line used by {@link #equals(Object)} and {@link #hashCode()}: its node reference once
	 * saved, so that a bcpg:parentLevel loop read from the repository no longer recurses until StackOverflowError
	 * (#39409); the parent line itself while it only lives in memory, as before.
	 *
	 * @return the node reference of the parent, the parent line when it has none, or null without parent
	 */
	private Object parentIdentity() {
		if (parent == null) {
			return null;
		}
		return parent.getNodeRef() != null ? parent.getNodeRef() : parent;
	}

	/**
	 * Short description of the parent line for {@link #toString()}, which must not print the parent chain: it never
	 * ends on a bcpg:parentLevel loop (#39409).
	 *
	 * @return the node reference of the parent, else its ingredient, or null without parent
	 */
	private Object parentLabel() {
		if (parent == null) {
			return null;
		}
		return parent.getNodeRef() != null ? parent.getNodeRef() : parent.getIng();
	}

	/** {@inheritDoc} */
	@Override
	public Boolean shouldDetailIfZero() {
		return true;
	}

}
