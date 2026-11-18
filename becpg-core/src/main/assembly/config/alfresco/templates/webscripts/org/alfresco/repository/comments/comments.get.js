<import resource="classpath:alfresco/templates/webscripts/org/alfresco/repository/requestutils.lib.js">
<import resource="classpath:alfresco/templates/webscripts/org/alfresco/repository/generic-paged-results.lib.js">
<import resource="classpath:alfresco/templates/webscripts/org/alfresco/repository/comments/comments.lib.js">

/**
 * beCPG - with threaded=true, pages the root comments only and nests their replies (#37724).
 * Without it the list stays flat, as Alfresco returns it, each reply carrying "replyTo".
 */
var REPLY_TO_ASSOC = "bcpg:commentReplyTo";

function isReply(node)
{
   var replyAssocs = node.assocs[REPLY_TO_ASSOC];
   return replyAssocs != null && replyAssocs.length > 0;
}

function getRootComments(nodes)
{
   var roots = [];
   for (var i = 0; i < nodes.length; i++)
   {
      if (!isReply(nodes[i]))
      {
         roots.push(nodes[i]);
      }
   }
   return roots;
}

function compareCreated(a, b)
{
   return a.properties["cm:created"].getTime() - b.properties["cm:created"].getTime();
}

/**
 * A restricted reply under an open comment must stay hidden from an external user.
 * The node service already drops unreadable sources; the check keeps that guarantee
 * explicit here, where the replies are read.
 */
function getReadableReplies(node)
{
   var replyNodes = node.sourceAssocs[REPLY_TO_ASSOC],
      readable = [];
   if (replyNodes != null)
   {
      for (var i = 0; i < replyNodes.length; i++)
      {
         if (replyNodes[i].hasPermission("Read"))
         {
            readable.push(replyNodes[i]);
         }
      }
   }
   return readable.sort(compareCreated);
}

function getThreadData(node)
{
   var data = getCommentData(node),
      replyNodes = getReadableReplies(node),
      replies = [];
   for (var i = 0; i < replyNodes.length; i++)
   {
      replies.push(getCommentData(replyNodes[i]));
   }
   data.replies = replies;
   return data;
}

/**
 * Get all comments for a node
 */
function getCommentsList(node, index, count, reverse, threaded)
{
   // Comments are in repository order, oldest to newest
   var nodes = getComments(node);

   if (threaded)
   {
      nodes = getRootComments(nodes);
   }

   // Don't want to mutate the result.items array. Therefore we use slice(0) to get a (shallow) copy of it.
   if (reverse == "true" && nodes.length > 0)
   {
      nodes = nodes.slice(0).reverse();
   }

   return getPagedResultsData(nodes, index, count, threaded ? getThreadData : getCommentData);
}

function main()
{
   // get requested node
   var node = getRequestNode();
   if (status.getCode() != status.STATUS_OK)
   {
      return;
   }

   // process additional parameters
   var reverse = args["reverse"] != undefined ? args["reverse"] : "false";
   var index = args["startIndex"] != undefined ? parseInt(args["startIndex"]) : 0;
   var count = args["pageSize"] != undefined ? parseInt(args["pageSize"]) : 10;
   var threaded = args["threaded"] == "true";

   model.data = getCommentsList(node, index, count, reverse, threaded);
   model.node = node;
}

main();
