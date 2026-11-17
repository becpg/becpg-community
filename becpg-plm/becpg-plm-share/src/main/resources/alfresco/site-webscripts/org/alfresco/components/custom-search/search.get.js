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
        var formJson = jsonUtils.toObject(model.searchQuery);

        if (formJson!=null && formJson.length !== 0)
        {
            datatype = formJson.datatype;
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
 * Results come first: reached without term, tag or query, the page lists the default type,
 * most recently modified first, instead of waiting for criteria.
 */
function applyDefaultSearch()
{
    var defaultType = getDefaultSearchType();
    // Request arguments are Java strings: concatenating turns them into script strings before measuring them
    var criteria = "" + model.searchTerm + model.searchTag + model.searchQuery;
    if (defaultType == null || criteria.length !== 0)
    {
        return;
    }

    model.searchQuery = jsonUtils.toJSONString({ datatype : "" + defaultType });
    if (page.url.args["s"] == null)
    {
        model.searchSort = DEFAULT_SEARCH_SORT;
    }

    for (var i = 0; i < model.widgets.length; i++)
    {
        if (model.widgets[i].id == "Search")
        {
            model.widgets[i].options.searchQuery = model.searchQuery;
            model.widgets[i].options.initialSort = model.searchSort;
            model.widgets[i].options.defaultSearch = true;
        }
    }
}

applyDefaultSearch();
advSearch();
customSearchMain();
