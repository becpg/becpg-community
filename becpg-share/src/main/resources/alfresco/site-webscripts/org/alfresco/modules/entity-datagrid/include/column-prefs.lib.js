/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG.
 *
 *  This file is part of beCPG
 *
 *  beCPG is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  beCPG is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/

/**
 * Resolves where the column choices of a datagrid are read (#38544).
 *
 * The column chooser saves the choices of an item type under the entity type carrying the list:
 * <root>.entityType.<entityType>.<itemType>. Those choices win; without them the choices saved
 * for the item type alone, <root>.<itemType>, still apply, so the choices saved before the
 * entity type was taken into account stay valid. The fallback is per item type, not per column:
 * the chooser always saves every column it offers.
 *
 * @param prefsRoot the preference path of the datagrid choices, scope included
 * @param entityType the type of the entity carrying the list (bcpg:finishedProduct), or null
 * @param readPreference function(path) giving the preference node at a dotted path, or null
 */
function ColumnPrefsResolver(prefsRoot, entityType, readPreference) {
    this.prefsRoot = prefsRoot;
    this.entityTypeKey = ColumnPrefsResolver.toEntityTypeKey(entityType);
    this.readPreference = readPreference;
}

/** Segment under which the choices of each entity type are saved. */
ColumnPrefsResolver.ENTITY_TYPE_SEGMENT = "entityType";

/** A prefixed type name, the only shape accepted in a preference path. */
ColumnPrefsResolver.ENTITY_TYPE_PATTERN = /^[A-Za-z0-9]+:[A-Za-z0-9_-]+$/;

/**
 * Gives the preference segment of an entity type (bcpg_finishedProduct), null when it is not a
 * prefixed type name.
 */
ColumnPrefsResolver.toEntityTypeKey = function ColumnPrefsResolver_toEntityTypeKey(entityType) {
    if (entityType != null && ColumnPrefsResolver.ENTITY_TYPE_PATTERN.test(entityType)) {
        return entityType.replace(":", "_");
    }
    return null;
};

/**
 * Gives the preference path of the choices of an item type: the one of the entity type when the
 * user saved choices there, the one of the item type otherwise.
 *
 * @param itemTypeKey the item type as a preference segment (bcpg_nutList)
 */
ColumnPrefsResolver.prototype.getItemTypePath = function ColumnPrefsResolver_getItemTypePath(itemTypeKey) {
    if (this.entityTypeKey !== null) {
        var entityTypePath = [ this.prefsRoot, ColumnPrefsResolver.ENTITY_TYPE_SEGMENT, this.entityTypeKey, itemTypeKey ].join(".");
        if (this.readPreference(entityTypePath) !== null) {
            return entityTypePath;
        }
    }
    return this.prefsRoot + "." + itemTypeKey;
};

/**
 * Gives the saved choice of a column.
 *
 * @param prefKey the column key, its first segment being the item type (bcpg_nutList.bcpg_nutListMini)
 * @return the preference node of the column, or null
 */
ColumnPrefsResolver.prototype.getColumnPreference = function ColumnPrefsResolver_getColumnPreference(prefKey) {
    var separator = prefKey.indexOf(".");
    if (separator < 0) {
        return this.readPreference(this.getItemTypePath(prefKey));
    }
    return this.readPreference(this.getItemTypePath(prefKey.substring(0, separator)) + prefKey.substring(separator));
};
