
/**
 * JS Controller for Share's footer component
 */

function getBeCPGAuthTocken(user) {
	for (var i in user.capabilities) {
		if (i.indexOf("beCPGAuthTocken_") == 0) {
			return i.substring(16);
		}
	}
	return null;
}

function main() {

	var basket = {
		id: "basket",
		name: "beCPG.component.Basket"
	};
	model.widgets = [basket];
    model.beCPGAuthTocken = getBeCPGAuthTocken(user);

	model.isAIEnable = (user != null && user.capabilities["isAIUser"] != null && user.capabilities["isAIUser"] == true) || false;

	model.isAILocked = (user != null && user.capabilities["isAIVisible"] == true && !model.isAIEnable) || false;

	if (model.isAIEnable || model.isAILocked) {

		var watson = {
			id: "Watson",
			name: "beCPG.component.Watson",
			options: {
				ticket: model.isAIEnable ? model.beCPGAuthTocken : null,
				locale: locale,
				locked: model.isAILocked
			}
		};
		model.widgets.push(watson);

	}
}

main();

