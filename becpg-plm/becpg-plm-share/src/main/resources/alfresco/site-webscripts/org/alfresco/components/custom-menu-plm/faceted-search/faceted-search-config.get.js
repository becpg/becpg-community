/*
 * Search Manager (faceted-search-config page): a filter can be restricted to some searched types of the beCPG search
 * (#35261). The types are the "becpgTypes" custom property of the filter, edited in the create and edit dialogs and
 * shown in a column of the filter list. The beCPG search reads them, subtypes included.
 */
var TYPES_PROPERTY = "becpgTypes",
    TYPES_PROPERTY_NAME = "{http://www.alfresco.org/model/solrfacetcustomproperty/1.0}" + TYPES_PROPERTY,
    TYPES_VALUE_FIELD = "customProperties." + TYPES_PROPERTY + ".value",
    TYPES_NAME_FIELD = "customProperties." + TYPES_PROPERTY + ".name",
    CUSTOM_PROPERTIES_FORM_FIELD = "FORM_HIDDEN_CUSTOM_PROPS",
    FACET_QNAME_FORM_FIELD = "FORM_FACET_QNAME",
    FACET_QNAME_INLINE_EDIT = "SEARCH_CONFIG_FACET_QNAME",
    FACET_QNAME_HEADER = "SEARCH_CONFIG_FACET_QNAME_HEADER",
    FACET_QNAME_CELL = "SEARCH_CONFIG_FACET_QNAME_CELL",
    ALL_PRODUCTS_TYPE = "bcpg:product",
    ALL_PRODUCTS_LABEL = "search.form.label.bcpg_product",
    BECPG_URI = "{http://www.bcpg.fr/model/becpg/1.0}",
    MODEL_KEYS = [ "widgets", "widgetsForHeader", "config", "publishPayload" ];

/*
 * Fields the beCPG search counts although the Alfresco list of facetable properties leaves them out: associations,
 * counted by the index, and a text property that is not facetable for Solr.
 */
var EXTRA_FACET_FIELDS = [
    { longqname: BECPG_URI + "clients", shortqname: "bcpg:clients" },
    { longqname: BECPG_URI + "suppliers", shortqname: "bcpg:suppliers" },
    { longqname: BECPG_URI + "nutrientProfilingClass", shortqname: "bcpg:nutrientProfilingClass" }
];

/**
 * Lists the searched types a filter can serve: every product type, then the types of the advanced search forms.
 */
function getSearchableTypes()
{
    var types = [ { value: ALL_PRODUCTS_TYPE, label: msg.get(ALL_PRODUCTS_LABEL) } ], known = {};
    known[ALL_PRODUCTS_TYPE] = true;
    var formsElements = config.scoped["AdvancedSearch"]["advanced-search"].getChildren("forms");
    for (var x = 0; x < formsElements.size(); x++)
    {
        var forms = formsElements.get(x).childrenMap["form"];
        for (var i = 0; forms != null && i < forms.size(); i++)
        {
            var type = "" + forms.get(i).value, labelId = forms.get(i).attributes["labelId"];
            if (!known[type])
            {
                known[type] = true;
                types.push({ value: type, label: labelId != null ? msg.get(labelId) : type });
            }
        }
    }
    return types;
}

function toTypeLabels(types)
{
    var labels = {};
    for (var i = 0; i < types.length; i++)
    {
        labels[types[i].value] = types[i].label;
    }
    return labels;
}

/**
 * Finds every place of a widget in the page model: the widget list holding it and its index.
 */
function findWidgets(node, widgetId, found)
{
    if (node instanceof Array)
    {
        for (var i = 0; i < node.length; i++)
        {
            if (node[i] != null && node[i].id === widgetId)
            {
                found.push({ list: node, index: i, widget: node[i] });
            }
            findWidgets(node[i], widgetId, found);
        }
    }
    else if (node != null && typeof node === "object")
    {
        for (var k = 0; k < MODEL_KEYS.length; k++)
        {
            if (node[MODEL_KEYS[k]] != null)
            {
                findWidgets(node[MODEL_KEYS[k]], widgetId, found);
            }
        }
    }
    return found;
}

/**
 * Inserts new widgets after each place of a widget, from the last place so that the indexes stay valid.
 */
function insertAfter(widgetId, createWidgets)
{
    var places = findWidgets(model.jsonModel, widgetId, []);
    for (var i = places.length - 1; i >= 0; i--)
    {
        var widgets = createWidgets();
        for (var j = widgets.length - 1; j >= 0; j--)
        {
            places[i].list.splice(places[i].index + 1, 0, widgets[j]);
        }
    }
}

function createTypeFormFields(types)
{
    return [ {
        id: "FORM_BECPG_TYPES_NAME",
        name: "alfresco/forms/controls/HiddenValue",
        config: {
            fieldId: "BECPG_TYPES_NAME",
            name: TYPES_NAME_FIELD,
            value: TYPES_PROPERTY_NAME
        }
    }, {
        id: "FORM_BECPG_TYPES",
        name: "becpg/search/FacetTypesControl",
        config: {
            fieldId: "BECPG_TYPES",
            name: TYPES_VALUE_FIELD,
            value: [],
            label: msg.get("faceted-search-config.becpgTypes.label"),
            description: msg.get("faceted-search-config.becpgTypes.description"),
            useSimpleValues: true,
            widgets: [ {
                name: "alfresco/forms/controls/DojoSelect",
                config: {
                    fieldId: "BECPG_TYPES_TYPE",
                    name: "value",
                    value: "",
                    label: msg.get("faceted-search-config.becpgTypes.type.label"),
                    optionsConfig: {
                        fixed: types
                    }
                }
            } ],
            valueDisplayMap: types
        }
    } ];
}

function createTypeColumnHeader()
{
    return [ {
        id: "SEARCH_CONFIG_BECPG_TYPES_HEADER",
        name: "alfresco/documentlibrary/views/layouts/HeaderCell",
        config: {
            label: msg.get("faceted-search-config.becpgTypes.label"),
            sortable: false
        }
    } ];
}

function createTypeColumnCell(types)
{
    return [ {
        id: "SEARCH_CONFIG_BECPG_TYPES_CELL",
        name: "alfresco/documentlibrary/views/layouts/Cell",
        config: {
            additionalCssClasses: "mediumpad",
            width: "",
            widgets: [ {
                id: "SEARCH_CONFIG_BECPG_TYPES",
                name: "becpg/search/FacetTypesProperty",
                config: {
                    propertyToRender: TYPES_VALUE_FIELD,
                    typeLabels: toTypeLabels(types),
                    warnIfNotAvailable: true,
                    warnIfNotAvailableMessage: msg.get("faceted-search-config.becpgTypes.all")
                }
            } ]
        }
    } ];
}

/**
 * Adds the fields the beCPG search counts to the field choices, once since the choices are shared.
 */
function addExtraFacetFields()
{
    var places = findWidgets(model.jsonModel, FACET_QNAME_FORM_FIELD, []);
    for (var i = 0; i < places.length; i++)
    {
        var choices = places[i].widget.config.optionsConfig.fixed, known = {};
        for (var j = 0; j < choices.length; j++)
        {
            known[choices[j].longqname] = true;
        }
        for (var k = 0; k < EXTRA_FACET_FIELDS.length; k++)
        {
            var field = EXTRA_FACET_FIELDS[k];
            if (!known[field.longqname])
            {
                var label = field.shortqname + " (" + msg.get("faceted-search-config.becpg.field." + field.shortqname.replace(":", "_")) + ")";
                choices.push({ longqname: field.longqname, value: field.longqname, displayName: label, label: label });
            }
        }
    }
}

/**
 * The inline change of the field of a filter sends no custom property, so that it keeps its types.
 */
function keepCustomPropertiesOnInlineFieldChange()
{
    var places = findWidgets(model.jsonModel, FACET_QNAME_INLINE_EDIT, []);
    for (var i = 0; i < places.length; i++)
    {
        delete places[i].widget.config.hiddenDataRules;
    }
}

function addTypesToSearchManager()
{
    var types = getSearchableTypes();
    insertAfter(CUSTOM_PROPERTIES_FORM_FIELD, function()
    {
        return createTypeFormFields(types);
    });
    insertAfter(FACET_QNAME_HEADER, createTypeColumnHeader);
    insertAfter(FACET_QNAME_CELL, function()
    {
        return createTypeColumnCell(types);
    });
    addExtraFacetFields();
    keepCustomPropertiesOnInlineFieldChange();
}

addTypesToSearchManager();
