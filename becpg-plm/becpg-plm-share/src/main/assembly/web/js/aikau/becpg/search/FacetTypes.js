/**
 * Reads the searched types a Search Manager filter serves (its "becpgTypes" custom property): a list of prefixed type
 * names, or the comma separated text a default filter with a single type returns.
 *
 * @module becpg/search/FacetTypes
 * @author Matthieu Laborie
 */
define([ "dojo/_base/array" ], function(array)
{
    var TYPE_SEPARATOR = ",";

    function trim(text)
    {
        return text.replace(/^\s+|\s+$/g, "");
    }

    function isTypeName(typeName)
    {
        return typeName.length > 0;
    }

    return {

        /**
         * Gives the types of a filter as a list.
         *
         * @param {string|string[]} value the custom property value, may be undefined
         * @returns {string[]} the prefixed type names, empty when the filter serves every type
         */
        toList : function becpg_search_FacetTypes__toList(value)
        {
            if (value instanceof Array)
            {
                return array.filter(array.map(value, function(typeName)
                {
                    return trim("" + typeName);
                }), isTypeName);
            }
            if (typeof value === "string")
            {
                return array.filter(array.map(value.split(TYPE_SEPARATOR), trim), isTypeName);
            }
            return [];
        }
    };
});
