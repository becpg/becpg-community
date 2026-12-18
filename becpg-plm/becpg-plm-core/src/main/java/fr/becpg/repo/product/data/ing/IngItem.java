/*
 * 
 */
package fr.becpg.repo.product.data.ing;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.repository.annotation.AlfCacheable;
import fr.becpg.repo.repository.annotation.AlfMultiAssoc;
import fr.becpg.repo.repository.annotation.AlfProp;
import fr.becpg.repo.repository.annotation.AlfQname;
import fr.becpg.repo.repository.annotation.AlfType;

/**
 * <p>IngItem class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@AlfType
@AlfQname(qname = "bcpg:ing")
@AlfCacheable(isCharact = true)
public class IngItem extends CompositeLabeling {

	/**
	 * 
	 */
	private static final long serialVersionUID = -958461714975420707L;

	private String charactName;

	private String ingCEECode;

	private String ingCASCode;
	
	private String regulatoryCode;

	private String ingAllergensQtyPerc;

	private IngTypeItem ingType;

	private List<NodeRef> ingTypes = new ArrayList<>();

	private Boolean isSubstanceOfVeryHighConcern;

	private Set<NodeRef> pluralParents = new HashSet<>();

	private List<NodeRef> allergenList = new ArrayList<>();

	/**
	 * <p>Constructor for IngItem.</p>
	 */
	public IngItem() {
		super();
	}

	/**
	 * <p>Constructor for IngItem.</p>
	 *
	 * @param ingItem a {@link fr.becpg.repo.product.data.ing.IngItem} object.
	 */
	public IngItem(IngItem ingItem) {
		super(ingItem);
		this.ingCEECode = ingItem.ingCEECode;
		this.ingType = ingItem.ingType;
		this.ingTypes = ingItem.ingTypes != null ? new ArrayList<>(ingItem.ingTypes) : new ArrayList<>();
		this.charactName = ingItem.charactName;
		this.ingAllergensQtyPerc = ingItem.ingAllergensQtyPerc;
		this.isSubstanceOfVeryHighConcern = ingItem.isSubstanceOfVeryHighConcern;
	}

	/**
	 * <p>Getter for the field <code>charactName</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:charactName")
	public String getCharactName() {
		return charactName;
	}

	/**
	 * <p>Setter for the field <code>charactName</code>.</p>
	 *
	 * @param charactName a {@link java.lang.String} object.
	 */
	public void setCharactName(String charactName) {
		this.charactName = charactName;
	}

	/** {@inheritDoc} */
	@Override
	public String getLegalName(Locale locale) {
		String ret = MLTextHelper.getClosestValue(legalName, locale);

		if (ret == null || ret.isEmpty()) {
			return charactName;
		}

		return ret;
	}

	/**
	 * <p>Getter for the field <code>ingCEECode</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingCEECode")
	public String getIngCEECode() {
		return ingCEECode;
	}

	/**
	 * <p>Setter for the field <code>ingCEECode</code>.</p>
	 *
	 * @param ingCEECode a {@link java.lang.String} object.
	 */
	public void setIngCEECode(String ingCEECode) {
		this.ingCEECode = ingCEECode;
	}

	/**
	 * <p>Getter for the field <code>ingCASCode</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:casNumber")
	public String getIngCASCode() {
		return ingCASCode;
	}

	/**
	 * <p>Setter for the field <code>ingCASCode</code>.</p>
	 *
	 * @param ingCASCode a {@link java.lang.String} object.
	 */
	public void setIngCASCode(String ingCASCode) {
		this.ingCASCode = ingCASCode;
	}

	/**
	 * <p>Getter for the field <code>regulatoryCode</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:regulatoryCode")
	public String getRegulatoryCode() {
		return regulatoryCode;
	}

	/**
	 * <p>Setter for the field <code>regulatoryCode</code>.</p>
	 *
	 * @param regulatoryCode a {@link java.lang.String} object
	 */
	public void setRegulatoryCode(String regulatoryCode) {
		this.regulatoryCode = regulatoryCode;
	}

	/**
	 * <p>Getter for the field <code>ingAllergensQtyPerc</code>.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingAllergensQtyPerc")
	public String getIngAllergensQtyPerc() {
		return ingAllergensQtyPerc;
	}

	/**
	 * <p>Setter for the field <code>ingAllergensQtyPerc</code>.</p>
	 *
	 * @param ingAllergensQtyPerc a {@link java.lang.String} object
	 */
	public void setIngAllergensQtyPerc(String ingAllergensQtyPerc) {
		this.ingAllergensQtyPerc = ingAllergensQtyPerc;
	}

	/**
	 * <p>getAllergensQtyMap.</p>
	 *
	 * @return a {@link java.util.Map} object
	 */
	public Map<String, Double> getAllergensQtyMap() {
		Map<String, Double> allergenMap = new HashMap<>();

		if (ingAllergensQtyPerc != null && !ingAllergensQtyPerc.isBlank()) {
			if (!ingAllergensQtyPerc.contains(",") && !ingAllergensQtyPerc.contains("|")) {
				allergenMap.put("ALL", Double.parseDouble(ingAllergensQtyPerc));
			} else {
				String[] allergenEntries = ingAllergensQtyPerc.split(",");
				for (String entry : allergenEntries) {
					String[] parts = entry.split("\\|");
					if (parts.length == 2) {
						String allergenCode = parts[0];
						Double allergenQty = Double.parseDouble(parts[1]);
						allergenMap.put(allergenCode, allergenQty);
					}
				}
			}
		}

		return allergenMap;
	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>Getter for the field <code>ingType</code>.</p>
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingTypeV2")
	@Override
	public IngTypeItem getIngType() {
		return ingType;
	}

	/** {@inheritDoc} */
	@Override
	public void setIngType(IngTypeItem ingType) {
		this.ingType = ingType;
	}

	/**
	 * Returns the allowed ingredient types configured for this ingredient.
	 *
	 * @return list of ingredient type nodeRefs
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:ingTypes")
	public List<NodeRef> getIngTypes() {
		return ingTypes;
	}

	/**
	 * Sets the allowed ingredient types configured for this ingredient.
	 *
	 * @param ingTypes list of ingredient type nodeRefs
	 */
	public void setIngTypes(List<NodeRef> ingTypes) {
		this.ingTypes = ingTypes;
	}

	/**
	 * Returns the distinct ordered union of the primary {@link #getIngType()} and {@link #getIngTypes()}.
	 *
	 * @return ordered list of all configured ingredient type nodeRefs
	 */
	public List<NodeRef> getAllIngTypes() {
		List<NodeRef> allTypes = new ArrayList<>();
		if (ingType != null && ingType.getNodeRef() != null) {
			allTypes.add(ingType.getNodeRef());
		}
		if (ingTypes != null) {
			for (NodeRef typeRef : ingTypes) {
				if (typeRef != null && !allTypes.contains(typeRef)) {
					allTypes.add(typeRef);
				}
			}
		}
		return allTypes;
	}

	/**
	 * <p>Getter for the field <code>isSubstanceOfVeryHighConcern</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	@AlfProp
	@AlfQname(qname = "bcpg:isSubstanceOfVeryHighConcern")
	public Boolean getIsSubstanceOfVeryHighConcern() {
		return isSubstanceOfVeryHighConcern;
	}

	/**
	 * <p>Setter for the field <code>isSubstanceOfVeryHighConcern</code>.</p>
	 *
	 * @param isSubstanceOfVeryHighConcern a {@link java.lang.Boolean} object
	 */
	public void setIsSubstanceOfVeryHighConcern(Boolean isSubstanceOfVeryHighConcern) {
		this.isSubstanceOfVeryHighConcern = isSubstanceOfVeryHighConcern;
	}

	/**
	 * <p>Getter for the field <code>pluralParents</code>.</p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Set<NodeRef> getPluralParents() {
		return pluralParents;
	}

	/**
	 * <p>Getter for the field <code>allergenList</code>.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	@AlfMultiAssoc
	@AlfQname(qname = "bcpg:ingAllergens")
	public List<NodeRef> getAllergenList() {
		return allergenList;
	}

	/**
	 * <p>Setter for the field <code>bioOrigin</code>.</p>
	 *
	 * @param allergenList a {@link java.util.List} object
	 */
	public void setAllergenList(List<NodeRef> allergenList) {
		this.allergenList = allergenList;
	}

	/** {@inheritDoc} */
	@Override
	public IngItem createCopy() {
		return new IngItem(this);
	}

	/** {@inheritDoc} */
	@Override
	public int hashCode() {
		final int prime = 31;
		int result = super.hashCode();
		result = prime * result + ((charactName == null) ? 0 : charactName.hashCode());
		result = prime * result + ((ingCASCode == null) ? 0 : ingCASCode.hashCode());
		result = prime * result + ((ingCEECode == null) ? 0 : ingCEECode.hashCode());
		result = prime * result + ((regulatoryCode == null) ? 0 : regulatoryCode.hashCode());
		result = prime * result + ((ingType == null) ? 0 : ingType.hashCode());
		result = prime * result + ((ingTypes == null) ? 0 : ingTypes.hashCode());
		result = prime * result + ((isSubstanceOfVeryHighConcern == null) ? 0 : isSubstanceOfVeryHighConcern.hashCode());
		result = prime * result + ((ingAllergensQtyPerc == null) ? 0 : ingAllergensQtyPerc.hashCode());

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
		IngItem other = (IngItem) obj;
		if (charactName == null) {
			if (other.charactName != null)
				return false;
		} else if (!charactName.equals(other.charactName))
			return false;
		if (ingCASCode == null) {
			if (other.ingCASCode != null)
				return false;
		} else if (!ingCASCode.equals(other.ingCASCode))
			return false;
		if (ingCEECode == null) {
			if (other.ingCEECode != null)
				return false;
		} else if (!ingCEECode.equals(other.ingCEECode))
			return false;
		if (regulatoryCode == null) {
			if (other.regulatoryCode != null)
				return false;
		} else if (!regulatoryCode.equals(other.regulatoryCode))
			return false;
		if (ingAllergensQtyPerc == null) {
			if (other.ingAllergensQtyPerc != null)
				return false;
		} else if (!ingAllergensQtyPerc.equals(other.ingAllergensQtyPerc))
			return false;
		if (ingType == null) {
			if (other.ingType != null)
				return false;
		} else if (!ingType.equals(other.ingType))
			return false;
		if (ingTypes == null) {
			if (other.ingTypes != null)
				return false;
		} else if (!ingTypes.equals(other.ingTypes))
			return false;
		if (isSubstanceOfVeryHighConcern == null) {
			if (other.isSubstanceOfVeryHighConcern != null)
				return false;
		} else if (!isSubstanceOfVeryHighConcern.equals(other.isSubstanceOfVeryHighConcern))
			return false;
		return true;
	}

}
