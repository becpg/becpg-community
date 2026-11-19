package fr.becpg.repo.sample;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Tests the presentable names of the PIF sample product.
 */
public class ProductInformationFileTestProductTest {

    @Test
    public void emojiAreRemovedFromTheName() {
        assertEquals("Moisturizing Body Milk - PIF sample", ProductInformationFileTestProduct.removeSymbols("🧴 Moisturizing Body Milk - PIF sample"));
        assertEquals("Standard Natural Olive Soap", ProductInformationFileTestProduct.removeSymbols("🧼 Standard Natural Olive Soap 🫒💧"));
        assertEquals("Body Milk", ProductInformationFileTestProduct.removeSymbols("Body ❤️ Milk"));
    }

    @Test
    public void namesWithoutEmojiAreKept() {
        assertEquals("Caprylic-Capric Triglyceride", ProductInformationFileTestProduct.removeSymbols("Caprylic-Capric Triglyceride"));
        assertEquals("Crème hydratante 200 mL", ProductInformationFileTestProduct.removeSymbols("Crème hydratante 200 mL"));
    }
}
