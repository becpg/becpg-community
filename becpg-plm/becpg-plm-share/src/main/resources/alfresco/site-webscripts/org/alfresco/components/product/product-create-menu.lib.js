/**
 * "Create..." menu of the product repository (#38472): the entries of the document library create
 * menu whose type is in the type menu of the repository, pointing to a destination folder.
 */
var ProductCreateMenu = {

   DEFAULT_TYPE_PREFIX: "bcpg:",

   ITEM_ID_PATTERN: /[?&]itemId=([^&\s]+)/,

   NODE_REF_TOKEN: "{nodeRef}",

   /**
    * Gives the type of an entry of the type menu: qa_nc is qa:nc, a bare name is a bcpg type.
    */
   toTypeQName: function ProductCreateMenu_toTypeQName(typeName)
   {
      return typeName.indexOf("_") > 0 ? typeName.replace("_", ":") : ProductCreateMenu.DEFAULT_TYPE_PREFIX + typeName;
   },

   /**
    * Gives the type a page link of the create menu creates, null when it creates no typed node.
    */
   getCreatedType: function ProductCreateMenu_getCreatedType(page)
   {
      var itemId = ProductCreateMenu.ITEM_ID_PATTERN.exec(page);
      return itemId !== null ? itemId[1] : null;
   },

   /**
    * Keeps the page links creating a type of the type menu, in their order, and points them to the
    * destination folder of the site.
    *
    * @param links the page links of the create menu ({icon, label, page})
    * @param typeNames the names of the type menu (finishedProduct, qa_nc)
    * @param target the site and the destination folder ({site, destination})
    * @return the menu entries ({icon, label, url}), the url relative to the page context
    */
   getEntries: function ProductCreateMenu_getEntries(links, typeNames, target)
   {
      var typeQNames = [], entries = [];
      for (var t = 0; t < typeNames.length; t++)
      {
         typeQNames.push(ProductCreateMenu.toTypeQName(typeNames[t]));
      }
      for (var i = 0; i < links.length; i++)
      {
         if (typeQNames.indexOf(ProductCreateMenu.getCreatedType(links[i].page)) >= 0)
         {
            entries.push(
            {
               icon: links[i].icon,
               label: links[i].label,
               url: "site/" + target.site + "/" + links[i].page.replace(ProductCreateMenu.NODE_REF_TOKEN, target.destination) + "&siteId=" + target.site
            });
         }
      }
      return entries;
   }
};
