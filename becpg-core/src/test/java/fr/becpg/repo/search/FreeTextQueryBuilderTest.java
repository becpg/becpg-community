package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import fr.becpg.repo.helper.BeCPGQueryHelper;

/**
 * Unit tests of {@link FreeTextQueryBuilder}: the typed text is searched word by word, never read as query syntax,
 * and searched as a whole on the code fields.
 */
public class FreeTextQueryBuilderTest {

	private static final List<String> ERP_CODE = List.of("bcpg:erpCode");

	@Test
	public void everyWordOfTwoCharactersOrMoreIsAlsoAPrefix() {
		assertEquals("(farine* OR farine) AND (de* OR de) AND (blé* OR blé)", FreeTextQueryBuilder.wordsQuery("farine de blé"));
		assertEquals("(fa* OR fa) AND (bl* OR bl)", FreeTextQueryBuilder.wordsQuery("fa bl"));
	}

	@Test
	public void singleCharacterWordIsSearchedAsAWord() {
		assertEquals("(vitamine* OR vitamine) AND C", FreeTextQueryBuilder.wordsQuery("vitamine C"));
	}

	@Test
	public void punctuationSeparatesWordsAndIsNeverSyntax() {
		assertEquals("R AND D", FreeTextQueryBuilder.wordsQuery("R&D"));
		assertEquals("", FreeTextQueryBuilder.wordsQuery("("));
		assertEquals("(sel* OR sel) AND (fin* OR fin)", FreeTextQueryBuilder.wordsQuery("sel: (fin*"));
	}

	@Test
	public void operatorWordsAreSearchedAsWords() {
		assertEquals("(sel* OR sel) AND \"AND\"", FreeTextQueryBuilder.wordsQuery("sel AND"));
		assertEquals("(farine* OR farine) AND \"or\" AND (sucre* OR sucre)", FreeTextQueryBuilder.wordsQuery("farine or sucre"));
	}

	@Test
	public void codeIsSearchedAsTypedUpperAndLowerCased() {
		assertEquals("@bcpg\\:erpCode:e330* OR @bcpg\\:erpCode:E330*", FreeTextQueryBuilder.codeQuery("e330", ERP_CODE));
	}

	@Test
	public void numericCodeIsSearchedWithAndWithoutLeadingZeros() {
		assertEquals(List.of("1234*", "0*1234"), FreeTextQueryBuilder.codePatterns("1234"));
		assertEquals(List.of("0001234*", "0*1234", "1234*"), FreeTextQueryBuilder.codePatterns("0001234"));
		assertEquals(List.of("000*"), FreeTextQueryBuilder.codePatterns("000"));
	}

	@Test
	public void codePunctuationIsEscaped() {
		assertEquals(List.of("\\.831*"), FreeTextQueryBuilder.codePatterns(".831"));
		assertEquals(List.of("77\\-92\\-9*"), FreeTextQueryBuilder.codePatterns("77-92-9"));
		assertEquals(List.of("R\\&D*", "r\\&d*"), FreeTextQueryBuilder.codePatterns("R&D"));
	}

	@Test
	public void textWithBlanksOrWithoutCodeFieldIsNotACode() {
		assertEquals("", FreeTextQueryBuilder.codeQuery("sel fin", ERP_CODE));
		assertEquals("", FreeTextQueryBuilder.codeQuery("E330", List.of()));
		assertEquals("", FreeTextQueryBuilder.codeQuery("*", ERP_CODE));
	}

	@Test
	public void suggestionQueryJoinsWordsAndCodes() {
		assertEquals("((e330* OR e330)) OR (@bcpg\\:erpCode:e330* OR @bcpg\\:erpCode:E330*)",
				FreeTextQueryBuilder.suggestionQuery("e330", ERP_CODE));
		assertEquals("@bcpg\\:erpCode:\\(*", FreeTextQueryBuilder.suggestionQuery("(", ERP_CODE));
		assertEquals("", FreeTextQueryBuilder.suggestionQuery("(", List.of()));
	}

	@Test
	public void builtQueriesAreValidFullTextQueries() {
		for (String typed : List.of("R&D", "(", "sel AND", "farine OR sucre", "\"sel\"", ".831", "77-92-9", "sel*", "a:b", "[1 TO 2]", "\\")) {
			String query = FreeTextQueryBuilder.suggestionQuery(typed, List.of("bcpg:erpCode", "bcpg:code"));
			assertTrue(typed + " -> " + query, BeCPGQueryHelper.isValidFTSQuery(query));
		}
	}

	@Test
	public void templateFieldsAreReadAndWrittenBack() {
		List<String> fields = FreeTextQueryBuilder.templateFields("%(cm:name  bcpg:erpCode bcpg:code)");

		assertEquals(List.of("cm:name", "bcpg:erpCode", "bcpg:code"), fields);
		assertEquals("%(cm:name bcpg:erpCode bcpg:code)", FreeTextQueryBuilder.toTemplate(fields));
		assertEquals(List.of(), FreeTextQueryBuilder.templateFields(null));
	}

	@Test
	public void searchTextKeepsItsSyntaxAndAddsCodesWhenPlain() {
		assertEquals("(PF12) OR (@bcpg\\:erpCode:PF12* OR @bcpg\\:erpCode:pf12*)", FreeTextQueryBuilder.searchTermQuery("PF12", ERP_CODE));
		assertEquals("cm:name:sel*", FreeTextQueryBuilder.searchTermQuery("cm:name:sel*", ERP_CODE));
		assertEquals("sel fin", FreeTextQueryBuilder.searchTermQuery("sel fin", ERP_CODE));
		assertEquals("sel", FreeTextQueryBuilder.searchTermQuery("sel", List.of()));
	}

	@Test
	public void unreadableSearchTextIsSearchedWordByWord() {
		assertEquals("(farine* OR farine) AND (sucre* OR sucre)", FreeTextQueryBuilder.searchTermQuery("farine (sucre", List.of()));
	}

	@Test
	public void plainTextHasNoFullTextSyntax() {
		assertTrue(FreeTextQueryBuilder.isPlainText(".831"));
		assertTrue(FreeTextQueryBuilder.isPlainText("sel fin"));
		assertFalse(FreeTextQueryBuilder.isPlainText("TYPE:\"bcpg:product\""));
		assertFalse(FreeTextQueryBuilder.isPlainText("sel OR poivre"));
		assertFalse(FreeTextQueryBuilder.isPlainText("sel -fin"));
		assertFalse(FreeTextQueryBuilder.isPlainText("sel*"));
	}
}
