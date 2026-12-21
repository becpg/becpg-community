var COMMENTS_TOPIC_NAME = "Comments";
var MAX_BATCH_SIZE = 50;
var NODEREF_REGEX = /^.+:\/\/.+\/.+$/;

/**
 * Counts the comments of a node the current user can read. The fm:commentCount property counts every comment,
 * including the restricted ones an external user cannot see.
 */
function countVisibleComments(node) {
    if (!node.hasAspect("fm:discussable")) {
        return 0;
    }
    var forums = node.childAssocs["fm:discussion"];
    if (!forums || forums.length == 0) {
        return 0;
    }
    var commentsTopic = forums[0].childByNamePath(COMMENTS_TOPIC_NAME);
    if (!commentsTopic) {
        return 0;
    }
    var comments = commentsTopic.childAssocs["cm:contains"];
    return comments ? comments.length : 0;
}

function buildTaskEntry(nodeRef) {
    if (!nodeRef || !NODEREF_REGEX.test(nodeRef)) {
        return { nodeRef: String(nodeRef || ""), status: 400, task: null };
    }
    var task = null;
    try {
        task = search.findNode(nodeRef);
    } catch (e) {
        return { nodeRef: nodeRef, status: 403, task: null };
    }
    if (task == null) {
        return { nodeRef: nodeRef, status: 404, task: null };
    }
    if (!task.hasPermission("Read")) {
        return { nodeRef: nodeRef, status: 403, task: null };
    }

    var isRefusedEnabled = bProject.isRefusedEnabled(task);
    var deliverables = [];
    var urlMap = {};
    var contentMap = {};
    var commentCounts = {};

    commentCounts[task.nodeRef.toString()] = countVisibleComments(task);

    if (task.sourceAssocs["pjt:dlTask"] != null) {
        for (var i = 0; i < task.sourceAssocs["pjt:dlTask"].length; i++) {
            var deliverable = task.sourceAssocs["pjt:dlTask"][i];
            if (deliverable.properties["pjt:dlScriptExecOrder"] == null ||
                deliverable.properties["pjt:dlScriptExecOrder"] == "None") {
                var delRef = deliverable.nodeRef.toString();
                contentMap[delRef] = [];
                commentCounts[delRef] = countVisibleComments(deliverable);

                var delContents = deliverable.assocs["pjt:dlContent"];
                if (delContents) {
                    for (var j = 0; j < delContents.length; j++) {
                        contentMap[delRef].push(delContents[j]);
                    }
                }

                var url = bProject.getDeliverableUrl(deliverable);
                if (url) {
                    var hasContentFromUrl = false;
                    if (url.indexOf("content:") === 0) {
                        var contentRef = decodeURIComponent(url.substring("content:".length));
                        if (contentRef && NODEREF_REGEX.test(contentRef)) {
                            var contentNode = search.findNode(contentRef);
                            if (contentNode) {
                                hasContentFromUrl = true;
                                contentMap[delRef].push(contentNode);
                            }
                        }
                    }
                    if (!hasContentFromUrl) {
                        urlMap[delRef] = url;
                    }
                }

                deliverables.push(deliverable);
            }
        }
    }

    return {
        nodeRef: nodeRef,
        status: 200,
        task: task,
        isRefusedEnabled: isRefusedEnabled,
        deliverables: deliverables,
        urlMap: urlMap,
        contentMap: contentMap,
        commentCounts: commentCounts
    };
}

function main() {
    if (!requestbody || !requestbody.content) {
        status.setCode(status.STATUS_BAD_REQUEST, "A JSON request body is required");
        return;
    }
    var payload = null;
    try {
        payload = jsonUtils.toObject(requestbody.content);
    } catch (e) {
        status.setCode(status.STATUS_BAD_REQUEST, "Malformed JSON body");
        return;
    }
    if (!payload || !payload.nodeRefs || !(payload.nodeRefs instanceof Array)) {
        status.setCode(status.STATUS_BAD_REQUEST, "nodeRefs array is required");
        return;
    }
    if (payload.nodeRefs.length > MAX_BATCH_SIZE) {
        status.setCode(status.STATUS_BAD_REQUEST, "At most " + MAX_BATCH_SIZE + " nodeRefs are allowed per call");
        return;
    }

    var results = [];
    for (var i = 0; i < payload.nodeRefs.length; i++) {
        results.push(buildTaskEntry(payload.nodeRefs[i]));
    }
    model.results = results;
}

main();
