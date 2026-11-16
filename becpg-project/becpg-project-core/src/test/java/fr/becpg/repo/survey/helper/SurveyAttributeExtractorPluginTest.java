package fr.becpg.repo.survey.helper;

import static org.junit.Assert.assertEquals;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.survey.SurveyModel;

public class SurveyAttributeExtractorPluginTest {

    private static final NodeRef QUESTION_NODE = new NodeRef("workspace://SpacesStore/question");

    private final SurveyAttributeExtractorPlugin plugin = new SurveyAttributeExtractorPlugin();

    @Test
    public void metadataKeyNamesTheSurveyQuestionList() {
        assertEquals("surveyQuestion", plugin.extractMetadataKey(SurveyModel.TYPE_SURVEY_QUESTION, QUESTION_NODE));
    }

    @Test
    public void metadataStillReturnsTheQuestionLabelProperty() {
        assertEquals("questionLabel", plugin.extractMetadata(SurveyModel.TYPE_SURVEY_QUESTION, QUESTION_NODE));
    }
}
