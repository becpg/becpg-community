/* beCPG : Get the compare report templates */

/** A node reference, the only shape accepted for the preselected entities. */
var NODE_REF_PATTERN = /^[a-z]+:\/\/[A-Za-z0-9]+\/[A-Za-z0-9-]+$/;

/**
 * Gives the entities picked before opening the dialog (selection menus), null when none is given
 * or when one of them is not a node reference.
 */
function getPreselectedEntities()
{
    if (!args.entities)
    {
        return null;
    }
    var nodeRefs = args.entities.split(",");
    for (var i = 0; i < nodeRefs.length; i++)
    {
        if (!NODE_REF_PATTERN.test(nodeRefs[i]))
        {
            return null;
        }
    }
    return nodeRefs.join(",");
}

function main()
{

    model.reportTpls = [];
    model.entities = "";
    model.versions = "";
    model.entity = args.entityNodeRef;
    try
    {
        var uri = "/becpg/report/compare/templates?entityNodeRef="+args.entityNodeRef;
        var connector = remote.connect("alfresco");
        var result = connector.get(uri);
        if (result.status.code == status.STATUS_OK && result != "{}")
        {
            var tpls = eval('(' + result.response + ')');
            model.reportTpls = tpls.reportTpls;
            model.entities = tpls.entities;
        }
    }
    catch (e)
    {
    }

    var preselectedEntities = getPreselectedEntities();
    if (preselectedEntities !== null)
    {
        model.entities = preselectedEntities;
    }

}

main();
