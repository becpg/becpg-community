/**
 * Shows the searched types a Search Manager filter serves, by their labels. A filter without types shows the
 * "not available" message, configured as the label of every type.
 *
 * @module becpg/search/FacetTypesProperty
 * @extends module:alfresco/renderers/Property
 * @author Matthieu Laborie
 */
define([ "dojo/_base/declare", "alfresco/renderers/Property", "dojo/_base/array", "becpg/search/FacetTypes" ], function(declare, Property,
        array, FacetTypes)
{
    var LABEL_SEPARATOR = ", ";

    return declare([ Property ],
    {
        /**
         * The label of each type, by prefixed type name.
         *
         * @instance
         * @type {object}
         * @default null
         */
        typeLabels : null,

        /**
         * Renders the labels of the types, empty when the filter serves every type.
         *
         * @instance
         * @param {string|string[]} property the prefixed type names
         * @returns {string} the rendered labels
         */
        getRenderedProperty : function becpg_search_FacetTypesProperty__getRenderedProperty(property)
        {
            var labels = array.map(FacetTypes.toList(property), function(typeName)
            {
                return (this.typeLabels && this.typeLabels[typeName]) || typeName;
            }, this);
            return this.encodeHTML(labels.join(LABEL_SEPARATOR));
        }
    });
});
