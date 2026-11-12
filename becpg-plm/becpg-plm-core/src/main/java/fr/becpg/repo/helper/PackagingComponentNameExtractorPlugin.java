package fr.becpg.repo.helper;

import java.util.Collection;
import java.util.Collections;

import javax.annotation.Nonnull;

import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.model.PackModel;
import fr.becpg.repo.dictionary.constraint.DynListConstraint;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.impl.AbstractExprNameExtractor;

/**
 * Names a packaging component line by the label of its component ("Cap", "Pump"), which is what
 * a breakdown listing the line among entities has to show instead of its technical node name. A
 * line stating no component is named after its type.
 *
 * @author matthieu
 */
@Service
public class PackagingComponentNameExtractorPlugin extends AbstractExprNameExtractor {

	private static final String NAMESPACE_SEPARATOR = ":";

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	/** {@inheritDoc} */
	@Override
	public Collection<QName> getMatchingTypes() {
		return Collections.singletonList(PackModel.TYPE_PACKAGING_COMPONENT_LIST);
	}

	/** {@inheritDoc} */
	@Override
	@Nonnull
	public String extractPropName(@Nonnull QName type, @Nonnull NodeRef nodeRef) {
		String component = (String) nodeService.getProperty(nodeRef, PackModel.PROP_PCL_COMPONENT);
		if ((component == null) || component.isBlank()) {
			return entityDictionaryService.getType(type).getTitle(entityDictionaryService);
		}
		PropertyDefinition property = entityDictionaryService.getProperty(PackModel.PROP_PCL_COMPONENT);
		if (property != null) {
			for (ConstraintDefinition constraint : property.getConstraints()) {
				if (constraint.getConstraint() instanceof DynListConstraint listOfValues) {
					return listOfValues.getDisplayLabel(component);
				}
			}
		}
		return component;
	}

	/** {@inheritDoc} */
	@Override
	@Nonnull
	public String extractMetadata(@Nonnull QName type, @Nonnull NodeRef nodeRef) {
		String[] parts = type.toPrefixString(namespaceService).split(NAMESPACE_SEPARATOR);
		return parts.length > 1 ? parts[1] : "";
	}

}
