<import resource="classpath:/alfresco/templates/org/alfresco/import/alfresco-util.js">

/* beCPG : Get the export search templates */
//TODO Move that to ASYNC see project-list-toolbar.js
//Add search widget
function getExportSearchTpls(datatype)
{
    var reportTpls = [];
    if (datatype != null && datatype.length > 0)
    {
        try
        {
            var uri = "/becpg/report/exportsearch/templates/" + datatype;
            var connector = remote.connect("alfresco");
            var result = connector.get(uri);
            if (result.status.code == status.STATUS_OK && result != "{}")
            {
                var tpls = eval('(' + result.response + ')');
                reportTpls = tpls.reportTpls;
            }
        }
        catch (e)
        {
        }
    }

    return reportTpls;
}
var DEFAULT_FACETS_KEY = "default", FACET_TYPES_SEPARATOR = ",", DEFAULT_MAX_RESULTS = 1000;

/**
 * Search modes the page offers: the keywords one is the default and stays out of the address
 */
var LEXICAL_MODE = "lexical", SEARCH_MODES = [ LEXICAL_MODE, "hybrid", "semantic" ], MODE_ARGUMENT = "m";

/**
 * Users allowed to configure the Search Manager filters: the administrators and this group
 */
var SEARCH_ADMINISTRATORS_GROUP = "GROUP_ALFRESCO_SEARCH_ADMINISTRATORS";

/**
 * The groups of the type menu, by searched type: a type listed nowhere goes to the last group
 */
var TYPE_GROUPS = [ {
    id : "products",
    types : [ "bcpg:product", "bcpg:finishedProduct", "bcpg:semiFinishedProduct", "bcpg:rawMaterial", "bcpg:packagingMaterial", "bcpg:packagingKit",
            "bcpg:logisticUnit", "bcpg:resourceProduct" ]
}, {
    id : "partners",
    types : [ "bcpg:client", "bcpg:supplier" ]
}, {
    id : "quality",
    types : [ "qa:nc", "qa:qualityControl", "qa:batch" ]
} ], OTHER_TYPE_GROUP = "other", TYPE_GROUP_MSG_PREFIX = "search.form.group.";

/**
 * The search mode asked in the address, the keywords one when none or an unknown one is given.
 */
function getSearchMode()
{
    var mode = page.url.args[MODE_ARGUMENT];
    for (var i = 0; mode != null && i < SEARCH_MODES.length; i++)
    {
        if (SEARCH_MODES[i] == mode)
        {
            return SEARCH_MODES[i];
        }
    }
    return LEXICAL_MODE;
}

/**
 * States whether the current user may open the Search Manager: an administrator, or a member of the
 * search administrators group, read from the repository once per page.
 */
function canConfigureFacets()
{
    if (user.isAdmin)
    {
        return true;
    }
    try
    {
        var result = remote.connect("alfresco").get("/api/people/" + encodeURIComponent(user.name) + "?groups=true");
        if (result.status.code == status.STATUS_OK)
        {
            var groups = jsonUtils.toObject(result.response).groups || [];
            for (var i = 0; i < groups.length; i++)
            {
                if (groups[i].itemName == SEARCH_ADMINISTRATORS_GROUP)
                {
                    return true;
                }
            }
        }
    }
    catch (e)
    {
        logger.log("The groups of the current user cannot be read: " + e);
    }
    return false;
}

/**
 * The group of the type menu a searched type belongs to.
 */
function getTypeGroup(type)
{
    for (var i = 0; i < TYPE_GROUPS.length; i++)
    {
        for (var j = 0; j < TYPE_GROUPS[i].types.length; j++)
        {
            if (TYPE_GROUPS[i].types[j] == type)
            {
                return TYPE_GROUPS[i].id;
            }
        }
    }
    return OTHER_TYPE_GROUP;
}

/**
 * The search forms split by group, in the order of the groups, the groups without form left out.
 */
function groupSearchForms(searchForms)
{
    var groupIds = [], formsByGroup = {}, groups = [];
    for (var i = 0; i < TYPE_GROUPS.length; i++)
    {
        groupIds.push(TYPE_GROUPS[i].id);
    }
    groupIds.push(OTHER_TYPE_GROUP);
    for (var j = 0; j < searchForms.length; j++)
    {
        var form = searchForms[j];
        if (form.type != null)
        {
            var groupId = getTypeGroup(form.type);
            formsByGroup[groupId] = formsByGroup[groupId] || [];
            formsByGroup[groupId].push(form);
        }
    }
    for (var k = 0; k < groupIds.length; k++)
    {
        if (formsByGroup[groupIds[k]])
        {
            groups.push({
                id : groupIds[k],
                label : msg.get(TYPE_GROUP_MSG_PREFIX + groupIds[k]),
                forms : formsByGroup[groupIds[k]]
            });
        }
    }
    return groups;
}

/**
 * The label of each searched type, by type, as the type menu shows it.
 */
function getTypeLabels(searchForms)
{
    var labels = {};
    for (var i = 0; i < searchForms.length; i++)
    {
        if (searchForms[i].type != null)
        {
            labels[searchForms[i].type] = searchForms[i].label;
        }
    }
    return labels;
}

/**
 * The most results the search page lists, from the "max-results" element of the Search
 * configuration. It replaces the stock "max-search-results" of Share, kept for the other searches.
 */
function getMaxSearchResults()
{
    var maxResultsConfig = config.scoped["Search"]["max-results"];
    var maxResults = maxResultsConfig != null ? parseInt(maxResultsConfig.value, 10) : NaN;
    return isNaN(maxResults) ? DEFAULT_MAX_RESULTS : maxResults;
}

/**
 * Reads the "facets" element of the Search configuration into a map of facet properties per
 * searched type; the entry declaring no type is stored under the default key.
 */
function getFacetFieldsByType()
{
    var fieldsByType = {};
    var facetsConfig = config.scoped["Search"]["facets"];
    var facets = facetsConfig != null ? facetsConfig.childrenMap["facet"] : null;
    for (var i = 0; facets != null && i < facets.size(); i++)
    {
        var facet = facets.get(i);
        var types = facet.attributes["types"];
        var typeNames = types != null ? ("" + types).split(FACET_TYPES_SEPARATOR) : [DEFAULT_FACETS_KEY];
        for (var j = 0; j < typeNames.length; j++)
        {
            fieldsByType[typeNames[j].replace(/^\s+|\s+$/g, "")] = ("" + facet.value).replace(/\s+/g, "");
        }
    }
    return fieldsByType;
}

function customSearchMain()
{
    // datatype
    var datatype = null;
    if (model.searchQuery !== null && model.searchQuery.length !== 0)
    {
        try
        {
            var formJson = jsonUtils.toObject(model.searchQuery);
            if (formJson != null && formJson.length !== 0)
            {
                datatype = formJson.datatype;
            }
        }
        catch (e)
        {
            model.searchQuery = "";
        }
    }

    model.exportSearchTpls = getExportSearchTpls(datatype);

    model.showWused = datatype != null;

	var repoconfig = config.scoped['Search']['search'].getChildValue('repository-search');
    // config override can force repository search on/off
    model.searchRepo = ((page.url.args["r"] == "true") || repoconfig == "always") && repoconfig != "none" && repoconfig != "context";

    var metadatas = config.scoped["Search"]["metadata"].childrenMap["show"];
    var metadataFields = "";
    for (var i = 0, metadata; i < metadatas.size(); i++)
    {
        if (metadataFields.length > 0)
        {
            metadataFields += ",";
        }
        metadata = metadatas.get(i);
        metadataFields += metadata.attributes["id"].replace(":", "_");
    }

    for (var i = 0; i < model.widgets.length; i++)
    {
        if (model.widgets[i].id == "Search")
        {
            model.widgets[i].name = "beCPG.custom.Search";
            model.widgets[i].options.metadataFields = metadataFields;
            model.widgets[i].options.facetFields = getFacetFieldsByType();
            model.widgets[i].options.maxSearchResults = getMaxSearchResults();
			model.widgets[i].options.initialSearchRepository = model.searchRepo;
            model.widgets[i].options.initialSearchMode = model.searchMode;
            model.widgets[i].options.typeLabels = getTypeLabels(model.searchForms);
            model.widgets[i].options.canConfigureFacets = model.canConfigureFacets;
        }
    }
}

function advSearch()
{
    // fetch the request params required by the advanced search component
    // template
    var siteId = (page.url.templateArgs["site"] != null) ? page.url.templateArgs["site"] : "";

    // get the search forms from the config
    var formsElements = config.scoped["AdvancedSearch"]["advanced-search"].getChildren("forms");
    var searchForms = [];

    searchForms.push(
    {
        id : "default",
        type : null,
        label : msg.get("search.form.types.label"),
        description : msg.get("search.form.types.description")
    });

    for (var x = 0, forms; x < formsElements.size(); x++)
    {
        forms = formsElements.get(x).childrenMap["form"];

        for (var i = 0, form, formId, label, desc; i < forms.size(); i++)
        {
            form = forms.get(i);

            // get optional attributes and resolve label/description text
            formId = form.attributes["id"];

            label = form.attributes["label"];
            if (label == null)
            {
                label = form.attributes["labelId"];
                if (label != null)
                {
                    label = msg.get(label);
                }
            }

            desc = form.attributes["description"];
            if (desc == null)
            {
                desc = form.attributes["descriptionId"];
                if (desc != null)
                {
                    desc = msg.get(desc);
                }
            }

            // create the model object to represent the form definition
            searchForms.push(
            {
                id : formId ? formId : "search",
                type : form.value,
                label : label ? label : form.value,
                description : desc ? desc : ""
            });
        }
    }

    // Prepare the model
    var repoconfig = config.scoped['Search']['search'].getChildValue('repository-search');
    // config override can force repository search on/off
    model.searchRepo = ((page.url.args["r"] == "true") || repoconfig == "always") && repoconfig != "none" && repoconfig != "context";
    model.searchScope = model.searchRepo? "repo" : model.searchAllSites?  "all_sites" : siteId;
    
    model.siteId = siteId;
    model.searchForms = searchForms;
    model.searchFormGroups = groupSearchForms(searchForms);
    model.searchMode = getSearchMode();
    model.canConfigureFacets = canConfigureFacets();
    model.searchPath = "{site}search?t={terms}&q={query}&r={repo}";
    
    
    // Widget instantiation metadata...
    var advancedSearch =
    {
        id : "AdvancedSearch",
        name : "Alfresco.AdvancedSearch",
        options :
        {
            siteId : model.siteId,
            savedQuery : model.searchQuery,
            searchScope : model.searchScope,
            searchForms : model.searchForms,
            searchPath : model.searchPath
        }
    };

    model.widgets.push(advancedSearch);
}

var DEFAULT_SEARCH_SORT = "cm:modified|false";

/**
 * The type the user last picked in the type menu, kept in the user preferences by the page: a type,
 * or ALL_SEARCH_TYPES for every type.
 */
var SEARCH_PREFERENCES = "fr.becpg.search", SEARCH_TYPE_PREFERENCE = "type", ALL_SEARCH_TYPES = "all";

/**
 * Returns the type of the first advanced search form of the configuration, or null when none is configured.
 */
function getDefaultSearchType()
{
    var formsElements = config.scoped["AdvancedSearch"]["advanced-search"].getChildren("forms");
    for (var x = 0, forms; x < formsElements.size(); x++)
    {
        forms = formsElements.get(x).childrenMap["form"];
        if (forms != null && forms.size() > 0)
        {
            return forms.get(0).value;
        }
    }
    return null;
}

/**
 * States whether a type is one of the type menu.
 */
function isSearchFormType(type)
{
    for (var i = 0; i < model.searchForms.length; i++)
    {
        if (model.searchForms[i].type == type)
        {
            return true;
        }
    }
    return false;
}

/**
 * The type searched when the request names none: the one the user last picked, else the first form of
 * the configuration (finished product). Null when the user picked every type.
 */
function getPreferredSearchType()
{
    var preferred = AlfrescoUtil.getPreferences(SEARCH_PREFERENCES)[SEARCH_TYPE_PREFERENCE];
    if (preferred != null && "" + preferred == ALL_SEARCH_TYPES)
    {
        return null;
    }
    if (preferred != null && isSearchFormType("" + preferred))
    {
        return "" + preferred;
    }
    return getDefaultSearchType();
}

/**
 * The query of the request with the given type when it names none, as a JSON string.
 */
function withSearchType(searchQuery, type)
{
    var query = {};
    if (searchQuery.length !== 0)
    {
        try
        {
            query = jsonUtils.toObject(searchQuery) || {};
        }
        catch (e)
        {
            query = {};
        }
    }
    if (query.datatype == null || ("" + query.datatype).length === 0)
    {
        query.datatype = type;
    }
    return jsonUtils.toJSONString(query);
}

/**
 * The searched type is the preferred one when the request names none. Reached without term, tag or query,
 * the page lists it, most recently modified first, instead of waiting for criteria. A tag search stays on
 * every type: tags are put on documents too.
 */
function applyDefaultSearch()
{
    var preferredType = getPreferredSearchType();
    // Request arguments are Java strings: concatenating turns them into script strings before measuring them
    var searchTag = "" + model.searchTag, searchQuery = "" + model.searchQuery;
    if (preferredType == null || searchTag.length !== 0)
    {
        return;
    }

    var isDefaultSearch = ("" + model.searchTerm + searchQuery).length === 0;
    model.searchQuery = withSearchType(searchQuery, preferredType);
    if (isDefaultSearch && page.url.args["s"] == null)
    {
        model.searchSort = DEFAULT_SEARCH_SORT;
    }

    for (var i = 0; i < model.widgets.length; i++)
    {
        var options = model.widgets[i].options;
        if (model.widgets[i].id == "Search")
        {
            options.searchQuery = model.searchQuery;
            options.initialSort = model.searchSort;
            options.defaultSearch = isDefaultSearch;
        }
        else if (model.widgets[i].id == "AdvancedSearch")
        {
            options.savedQuery = model.searchQuery;
        }
    }
}

advSearch();
applyDefaultSearch();
customSearchMain();
