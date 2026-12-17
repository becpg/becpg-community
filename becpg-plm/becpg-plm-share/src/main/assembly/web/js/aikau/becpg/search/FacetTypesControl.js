/**
 * Picks the searched types a Search Manager filter serves, one type per entry. The value read from a default filter
 * with a single type is a text: it is turned into a list so that saving the filter keeps its type.
 *
 * @module becpg/search/FacetTypesControl
 * @extends module:alfresco/forms/controls/MultipleEntryFormControl
 * @author Matthieu Laborie
 */
define([ "dojo/_base/declare", "alfresco/forms/controls/MultipleEntryFormControl", "becpg/search/FacetTypes" ], function(declare,
        MultipleEntryFormControl, FacetTypes)
{
    return declare([ MultipleEntryFormControl ],
    {
        /**
         * Sets the types, as a list whatever the stored form.
         *
         * @instance
         * @param {string|string[]} value the prefixed type names
         */
        setValue : function becpg_search_FacetTypesControl__setValue(value)
        {
            this.inherited(arguments, [ FacetTypes.toList(value) ]);
        }
    });
});
