/**
 * Browser-side store for user interface state (chart type, Gantt format, collapsed twisters...).
 *
 * The values only describe how a screen is laid out, so they stay in the localStorage of the browser
 * instead of being posted to the repository preferences, which rewrite the whole preferences content of
 * the person on every change. Keys are prefixed with the user name so that two users of the same browser
 * keep separate values. A value still held by the repository preferences is read once and copied, so
 * that users keep their settings. Every access is guarded: when the storage is unavailable (private
 * browsing, quota, blocked storage) the store behaves as empty and nothing is written.
 *
 * The API follows Alfresco.service.Preferences (get / set / add / remove with an optional responseConfig)
 * so that callers only change the service they instantiate.
 *
 * @namespace beCPG.service
 * @class beCPG.service.LocalPreferences
 */
(function() {

    var KEY_PREFIX = "fr.becpg.ui.";

    var legacyPreferences = null;

    /**
     * LocalPreferences constructor.
     *
     * @return {beCPG.service.LocalPreferences} The new instance
     * @constructor
     */
    beCPG.service.LocalPreferences = function LocalPreferences_constructor() {
        return this;
    };

    /**
     * Builds the storage key of a preference for the current user.
     *
     * @param name {string} the preference name in dot notation
     * @return {string} the storage key
     */
    function storageKey(name) {
        return KEY_PREFIX + Alfresco.constants.USERNAME + "." + name;
    }

    /**
     * Reads the value of a preference held by the repository preferences rendered with the page.
     *
     * @param name {string} the preference name in dot notation
     * @return {object} the value, or null when the preference is not set
     */
    function readLegacyValue(name) {
        try {
            if (legacyPreferences === null) {
                legacyPreferences = YAHOO.lang.JSON.parse(Alfresco.constants.USERPREFERENCES || "{}");
            }
            var value = Alfresco.util.findValueByDotNotation(legacyPreferences, name);
            return value !== undefined ? value : null;
        } catch (e) {
            return null;
        }
    }

    /**
     * Reads a stored item.
     *
     * @param key {string} the storage key
     * @return {object} an object holding the parsed value under "value", or null when nothing is stored
     */
    function readItem(key) {
        try {
            var raw = window.localStorage.getItem(key);
            return raw !== null ? { value: YAHOO.lang.JSON.parse(raw) } : null;
        } catch (e) {
            return null;
        }
    }

    /**
     * Writes an item, silently ignoring an unavailable storage.
     *
     * @param key {string} the storage key
     * @param value {object} the value to store
     */
    function writeItem(key, value) {
        try {
            window.localStorage.setItem(key, YAHOO.lang.JSON.stringify(value));
        } catch (e) {
            // storage unavailable: the setting only lasts for the page
        }
    }

    /**
     * Calls the success callback of a responseConfig the way Alfresco.util.Ajax does.
     *
     * @param responseConfig {object} the optional responseConfig of the caller
     */
    function callSuccess(responseConfig) {
        var callback = responseConfig ? responseConfig.successCallback : null;
        if (callback && typeof callback.fn === "function") {
            callback.fn.call(typeof callback.scope === "object" ? callback.scope : window, { json: null }, callback.obj);
        }
    }

    /**
     * Splits a comma separated multi value.
     *
     * @param value {object} the stored value
     * @return {Array} the values
     */
    function toValues(value) {
        return (typeof value === "string" && value.length > 0) ? value.split(",") : [];
    }

    beCPG.service.LocalPreferences.prototype = {

        /**
         * Gets a preference, copying the repository value into the browser on first read.
         *
         * @method get
         * @param name {string} the preference name in dot notation
         * @return {object} the value, or null when the preference is not set
         */
        get: function LocalPreferences_get(name) {
            var key = storageKey(name);
            var stored = readItem(key);
            if (stored !== null) {
                return stored.value;
            }
            var legacyValue = readLegacyValue(name);
            if (legacyValue !== null) {
                writeItem(key, legacyValue);
            }
            return legacyValue;
        },

        /**
         * Sets a preference.
         *
         * @method set
         * @param name {string} the preference name in dot notation
         * @param value {object} the value to store
         * @param responseConfig {object} optional, its successCallback is called once the value is stored
         */
        set: function LocalPreferences_set(name, value, responseConfig) {
            writeItem(storageKey(name), value);
            callSuccess(responseConfig);
        },

        /**
         * Adds a value to a comma separated multi value preference.
         *
         * @method add
         * @param name {string} the preference name in dot notation
         * @param value {string} the value to add
         * @param responseConfig {object} optional, its successCallback is called once the value is stored
         */
        add: function LocalPreferences_add(name, value, responseConfig) {
            var values = toValues(this.get(name));
            if (Alfresco.util.arrayIndex(values, value) === -1) {
                values.push(value);
            }
            this.set(name, values.join(","), responseConfig);
        },

        /**
         * Removes a value from a comma separated multi value preference, or the whole preference when no
         * value is given.
         *
         * @method remove
         * @param name {string} the preference name in dot notation
         * @param value {string} optional, the value to remove
         * @param responseConfig {object} optional, its successCallback is called once the value is stored
         */
        remove: function LocalPreferences_remove(name, value, responseConfig) {
            if (value === undefined || value === null) {
                // an explicit null, so that the repository value is not copied back on the next read
                writeItem(storageKey(name), null);
                callSuccess(responseConfig);
                return;
            }
            var values = toValues(this.get(name)), kept = [];
            for (var i = 0; i < values.length; i++) {
                if (values[i] !== value) {
                    kept.push(values[i]);
                }
            }
            this.set(name, kept.join(","), responseConfig);
        }
    };
})();
