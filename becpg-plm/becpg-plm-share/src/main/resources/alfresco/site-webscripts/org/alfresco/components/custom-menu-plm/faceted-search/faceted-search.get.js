/*
 * The faceted search page is merged into the search page (#37314): its facets, saved searches and
 * views are there. Old addresses and bookmarks land on the search page, in the same site.
 */
var SEARCH_PAGE = "search", PAGE_RELATIVE = "PAGE_RELATIVE", NAVIGATE_TOPIC = "ALF_NAVIGATE_TO_PAGE";

function redirectToSearchPage()
{
   var site = page.url.templateArgs.site;
   model.jsonModel.publishOnReady = [{
      publishTopic: NAVIGATE_TOPIC,
      publishPayload: {
         url: (site ? "site/" + site + "/" : "") + SEARCH_PAGE,
         type: PAGE_RELATIVE,
         target: "CURRENT"
      }
   }];
}

redirectToSearchPage();
