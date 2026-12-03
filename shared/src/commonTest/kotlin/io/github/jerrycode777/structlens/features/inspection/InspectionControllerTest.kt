package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentPhoto
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InspectionControllerTest {
    private val assessment = BuildingAssessment(id = "a-1", title = "Test home")
    private val saved = mutableListOf<BuildingAssessment>()
    private var stored = assessment
    private val validPhoto = PickedPhoto(TestImages.jpeg(TestImages.JFIF))

    /** Stands in for a live provider: not synthetic, and it records whether it was ever called. */
    private class LiveAgentDouble : VisionAgent {
        var photoCalls = 0
        var interviewCalls = 0

        override val isSynthetic: Boolean = false

        override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply {
            photoCalls++
            return AgentReply.Proposal(message = "A wall with a window.")
        }

        override suspend fun continueInterview(request: InterviewRequest): AgentReply {
            interviewCalls++
            return AgentReply.Proposal(message = "How many storeys are there?")
        }

        override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply =
            AgentReply.Proposal(message = "It describes a sign that needs a closer look.")
    }

    private fun controller(vararg replies: AgentReply) = controller(ScriptedVisionAgent.replaying(*replies))

    private fun controller(agent: VisionAgent?): InspectionController {
        val store =
            EvidencePhotoStore(
                Path(SystemTemporaryDirectory, "structlens-inspection-${Random.nextLong().toString(16)}"),
            )
        return InspectionController(
            agent = agent,
            photoStore = store,
            // Plays the store: applies the change to what is stored now and records every write.
            update = { _, change ->
                change(stored).also {
                    stored = it
                    saved += it
                }
            },
            // The test images have no decodable pixels, so they are passed on as stored.
            loadPhoto = { evidence ->
                store.read(evidence)?.let { AgentPhoto(evidence.id, evidence.subject, "image/jpeg", it) }
            },
        )
    }

    private fun profileAnswer(
        field: ProfileField,
        value: String,
    ) = ToolCall(
        id = "call-1",
        name = InspectionToolbox.UPDATE_PROFILE_ANSWER,
        arguments =
            buildJsonObject {
                put("field", field.name)
                put("value", value)
            },
    )

    @Test
    fun aPhotoIsStoredAsUnreviewedEvidenceWhenNoAgentIsSetUp() =
        runTest {
            val outcome = controller(agent = null).addPhoto(assessment, ElementType.FACADE, validPhoto)

            val evidence = outcome.assessment.evidence.single()
            assertEquals(ElementType.FACADE, evidence.subject)
            assertEquals(EvidenceQuality.NOT_REVIEWED, evidence.quality)
            assertEquals(InspectionNotice.NoAssistant, outcome.notice)
            assertTrue(outcome.assessment.observations.isEmpty())
            assertEquals(outcome.assessment, saved.last())
        }

    @Test
    fun aFileThatIsNotAnImageAddsNothing() =
        runTest {
            val outcome =
                controller(
                    agent = null,
                ).addPhoto(assessment, ElementType.WALL, PickedPhoto(byteArrayOf(1, 2, 3)))

            assertEquals(InspectionNotice.UnsupportedImage, outcome.notice)
            assertEquals(assessment, outcome.assessment)
            assertTrue(saved.isEmpty())
        }

    @Test
    fun whatAScriptedAgentSaysAboutAPhotoIsMarkedAsSynthetic() =
        runTest {
            val controller = controller(AgentReply.Proposal(message = "The photo shows the front of the house."))

            val outcome = controller.addPhoto(assessment, ElementType.FACADE, validPhoto)

            assertTrue(controller.isSynthetic)
            assertFalse(controller.requiresConsent)
            assertEquals("The photo shows the front of the house.", outcome.note?.text)
            assertEquals(true, outcome.note?.isSynthetic)
            // A remark about a photo is not an interview question.
            assertTrue(outcome.assessment.interview.isEmpty())
        }

    @Test
    fun aLiveAgentIsNotCalledWhenAPhotoIsAdded() =
        runTest {
            val agent = LiveAgentDouble()

            val outcome = controller(agent).addPhoto(assessment, ElementType.WALL, validPhoto)

            assertEquals(1, outcome.assessment.evidence.size)
            assertNull(outcome.notice)
            assertEquals(0, agent.photoCalls)
        }

    @Test
    fun aLiveAgentSeesAPhotoOnlyAfterTheOwnerAgreedToSendIt() =
        runTest {
            val agent = LiveAgentDouble()
            val controller = controller(agent)
            val withPhoto = controller.addPhoto(assessment, ElementType.WALL, validPhoto).assessment
            val photoId = withPhoto.evidence.single().id

            val refused = controller.analysePhoto(withPhoto, photoId, ownerAgreedToSend = false)
            assertEquals(InspectionNotice.AssistantFailed(AgentFailure.CONSENT_REQUIRED), refused.notice)
            assertEquals(0, agent.photoCalls)

            val sent = controller.analysePhoto(withPhoto, photoId, ownerAgreedToSend = true)
            assertNull(sent.notice)
            assertEquals(1, agent.photoCalls)
            assertEquals(false, sent.note?.isSynthetic)
        }

    @Test
    fun aLiveInterviewDoesNotStartWithoutAgreement() =
        runTest {
            val agent = LiveAgentDouble()
            val controller = controller(agent)

            val refused = controller.askNextQuestion(assessment, ownerAgreedToShare = false)
            assertEquals(InspectionNotice.AssistantFailed(AgentFailure.CONSENT_REQUIRED), refused.notice)
            assertEquals(0, agent.interviewCalls)

            val asked = controller.askNextQuestion(assessment, ownerAgreedToShare = true)
            assertEquals(
                "How many storeys are there?",
                asked.assessment.interview
                    .single()
                    .question,
            )
        }

    @Test
    fun aFailingAgentKeepsThePhotoAndReportsWhy() =
        runTest {
            val outcome =
                controller(
                    AgentReply.Failure(AgentFailure.NETWORK),
                ).addPhoto(assessment, ElementType.FACADE, validPhoto)

            assertEquals(1, outcome.assessment.evidence.size)
            assertEquals(InspectionNotice.AssistantFailed(AgentFailure.NETWORK), outcome.notice)
            assertNull(outcome.note)
        }

    @Test
    fun anAnswerIsSavedWithTheProfileFieldItChanged() =
        runTest {
            val controller =
                controller(
                    AgentReply.Proposal(message = "How many storeys are there?"),
                    AgentReply.Proposal(toolCalls = listOf(profileAnswer(ProfileField.STOREYS, "3"))),
                    AgentReply.Proposal(message = "Were any of them added later?"),
                )
            val asked = controller.askNextQuestion(assessment, ownerAgreedToShare = false).assessment
            assertEquals(Interviewer.AI_AGENT, asked.interview.single().askedBy)

            val outcome = controller.answer(asked, "Three.", ownerAgreedToShare = false)

            assertEquals(3, outcome.assessment.profile.storeys)
            val (answered, next) = outcome.assessment.interview
            assertEquals("Three.", answered.answer)
            assertEquals(setOf(ProfileField.STOREYS), answered.changedProfileFields)
            assertEquals("Were any of them added later?", next.question)
            assertEquals(outcome.assessment, saved.last())
        }

    @Test
    fun aBlankAnswerIsNotSent() =
        runTest {
            val outcome =
                controller(
                    AgentReply.Proposal(message = "Unused"),
                ).answer(assessment, "   ", ownerAgreedToShare = false)

            assertEquals(assessment, outcome.assessment)
            assertTrue(saved.isEmpty())
        }

    private val finding =
        AssessmentFinding(
            id = "unknown-foundation",
            ruleId = "unknown-foundation",
            title = "Foundation capacity is unknown",
            description = "Nothing is known about the foundation.",
            priority = InspectionPriority.INSUFFICIENT_INFORMATION,
            element = ElementType.FOUNDATION,
            sources = setOf(InformationSource.RULE_ENGINE),
            technicalBasis = "Foundations cannot be seen in photographs.",
            recommendedVerification = "Look for construction records.",
        )

    @Test
    fun anExplanationIsLoggedUnderItsFindingAndSaved() =
        runTest {
            val controller = controller(AgentReply.Proposal(message = "It means nobody knows how the base was built."))

            val outcome =
                controller.explainFinding(
                    assessment,
                    finding,
                    "Why does it matter?",
                    ownerAgreedToShare = false,
                    "English",
                )

            val entry = outcome.assessment.interview.single()
            assertEquals(finding.id, entry.findingId)
            assertEquals("Why does it matter?", entry.question)
            assertEquals("It means nobody knows how the base was built.", entry.answer)
            assertNull(outcome.notice)
            assertEquals(outcome.assessment, saved.last())
            // Explaining a finding never touches what the rule engine reads.
            assertEquals(assessment.profile, outcome.assessment.profile)
            assertTrue(outcome.assessment.observations.isEmpty())
        }

    @Test
    fun aLiveAgentExplainsNothingWithoutAgreement() =
        runTest {
            val controller = controller(LiveAgentDouble())

            val refused = controller.explainFinding(assessment, finding, null, ownerAgreedToShare = false, null)

            assertEquals(InspectionNotice.AssistantFailed(AgentFailure.CONSENT_REQUIRED), refused.notice)
            assertEquals(assessment, refused.assessment)
            assertTrue(saved.isEmpty())
        }

    @Test
    fun anExplanationThatReadsAsAVerdictIsWithheldAndNotLogged() =
        runTest {
            val controller = controller(AgentReply.Proposal(message = "The building is safe."))

            val outcome = controller.explainFinding(assessment, finding, null, ownerAgreedToShare = false, null)

            assertEquals(InspectionNotice.ReplyWithheld, outcome.notice)
            assertTrue(outcome.assessment.interview.isEmpty())
            assertTrue(saved.isEmpty())
        }

    @Test
    fun aWithheldRemarkAboutAPhotoIsAnnouncedInsteadOfShown() =
        runTest {
            val outcome =
                controller(AgentReply.Proposal(message = "The building is safe."))
                    .addPhoto(assessment, ElementType.FACADE, validPhoto)

            assertEquals(InspectionNotice.ReplyWithheld, outcome.notice)
            // The core's English placeholder never becomes the assistant's note.
            assertNull(outcome.note)
            assertEquals(1, outcome.assessment.evidence.size)
        }

    @Test
    fun aPhotoThatIsNotOfAHomeIsAnnouncedWithItsReasonInsteadOfTheEnglishPlaceholder() =
        runTest {
            val outcome =
                controller(ScriptedVisionAgent.reportingOutOfScope(PhotoScopeIssue.NOT_A_BUILDING))
                    .addPhoto(assessment, ElementType.FACADE, validPhoto)

            assertEquals(InspectionNotice.PhotoOutOfScope(PhotoScopeIssue.NOT_A_BUILDING), outcome.notice)
            assertNull(outcome.note)
            // The mark is stored with the photo, so it is still there after a restart.
            assertEquals(
                PhotoScopeIssue.NOT_A_BUILDING,
                saved
                    .last()
                    .evidence
                    .single()
                    .scopeIssue,
            )
            assertTrue(outcome.assessment.observations.isEmpty())
        }

    @Test
    fun addingAPhotoReportsItsStagesInOrder() =
        runTest {
            val stages = mutableListOf<InspectionStage>()

            controller(AgentReply.Proposal(message = "A wall with a window."))
                .addPhoto(assessment, ElementType.FACADE, validPhoto, stages::add)

            assertEquals(
                listOf(InspectionStage.STORING_PHOTO, InspectionStage.READING_PHOTO, InspectionStage.APPLYING_RULES),
                stages,
            )
        }

    @Test
    fun aPhotoStoredWithoutAnAssistantOnlyReportsThatItIsStored() =
        runTest {
            val stages = mutableListOf<InspectionStage>()

            controller(agent = null).addPhoto(assessment, ElementType.FACADE, validPhoto, stages::add)

            assertEquals(listOf(InspectionStage.STORING_PHOTO), stages)
        }

    @Test
    fun aWithheldInterviewReplyIsAnnouncedAndAsksNoQuestion() =
        runTest {
            val outcome =
                controller(AgentReply.Proposal(message = "The building is safe."))
                    .askNextQuestion(assessment, ownerAgreedToShare = false)

            assertEquals(InspectionNotice.ReplyWithheld, outcome.notice)
            assertTrue(outcome.assessment.interview.isEmpty())
        }

    // region removing and replacing a photo

    @Test
    fun removingAPhotoRemovesItsRecordWhatWasSeenOnlyInItAndItsFile() =
        runTest {
            val controller = controller(agent = null)
            val added = controller.addPhoto(assessment, ElementType.WALL, validPhoto).assessment
            val photo = added.evidence.single()
            stored =
                added.copy(
                    observations =
                        listOf(
                            StructuralObservation(
                                id = "o-crack",
                                indicator = StructuralIndicator.DIAGONAL_CRACK,
                                element = ElementType.WALL,
                                description = "A crack.",
                                source = InformationSource.AI_VISUAL_ANALYSIS,
                                confidence = EvidenceConfidence.MEDIUM,
                                evidenceIds = listOf(photo.id),
                            ),
                        ),
                )

            val outcome = controller.removePhoto(stored, photo.id)

            assertTrue(outcome.assessment.evidence.isEmpty())
            assertTrue(outcome.assessment.observations.isEmpty())
            assertEquals(outcome.assessment, stored)
            assertNull(outcome.notice)
        }

    @Test
    fun replacingAPhotoKeepsTheOldOneWhenTheNewOneCannotBeStored() =
        runTest {
            val controller = controller(agent = null)
            val before = controller.addPhoto(assessment, ElementType.WALL, validPhoto).assessment
            val old = before.evidence.single()

            val refused = controller.replacePhoto(before, old.id, PickedPhoto(byteArrayOf(1, 2, 3)))

            assertEquals(InspectionNotice.UnsupportedImage, refused.notice)
            assertEquals(listOf(old), stored.evidence)

            val replaced = controller.replacePhoto(stored, old.id, validPhoto)

            val now = replaced.assessment.evidence.single()
            assertTrue(now.id != old.id)
            assertEquals(ElementType.WALL, now.subject)
            assertEquals(replaced.assessment, stored)
        }

    @Test
    fun removingAPhotoOfAnAssessmentThatWasDeletedSaysSoAndWritesNothing() =
        runTest {
            val gone =
                InspectionController(
                    agent = null,
                    photoStore =
                        EvidencePhotoStore(
                            Path(SystemTemporaryDirectory, "structlens-inspection-${Random.nextLong().toString(16)}"),
                        ),
                    update = { _, _ -> null },
                )

            assertEquals(InspectionNotice.AssessmentGone, gone.removePhoto(assessment, "p1").notice)
        }

    // endregion

    /** A scripted agent that says how the facade looks, and lets the test act while the photo is "being analysed". */
    private class ColouringAgent(
        private val whileAnalysing: () -> Unit = {},
    ) : VisionAgent {
        override val isSynthetic: Boolean = true

        override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply {
            if (request.steps.isNotEmpty()) return AgentReply.Proposal(message = "A plastered facade.")
            whileAnalysing()
            val colour = { r: Int, g: Int, b: Int ->
                buildJsonObject {
                    put("r", r)
                    put("g", g)
                    put("b", b)
                }
            }
            val look =
                buildJsonObject {
                    put("wall_colour", colour(200, 180, 150))
                    put("roof_colour", colour(120, 60, 30))
                    put("wall_finish", "PLASTERED")
                }
            return AgentReply.Proposal(
                toolCalls = listOf(ToolCall("look", InspectionToolbox.DESCRIBE_BUILDING_APPEARANCE, look)),
            )
        }

        override suspend fun continueInterview(request: InterviewRequest): AgentReply = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply = AgentReply.Proposal()
    }

    @Test
    fun whatAPhotoAnalysisSaysAboutTheLookOfTheHomeReachesTheStoredAssessment() =
        runTest {
            val outcome = controller(ColouringAgent()).addPhoto(assessment, ElementType.FACADE, validPhoto)

            // Not only in what the call returned: in what the store holds.
            val photoId = stored.evidence.single().id
            val look = assertNotNull(stored.appearance, "The appearance was lost on the way to the store")
            assertEquals(AppearanceColour.seenInPhoto(0xC8B496, photoId), look.wallColour)
            assertEquals(AppearanceColour.seenInPhoto(0x783C1E, photoId), look.roofColour)
            assertEquals(AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, photoId), look.wallFinish)
            assertNull(look.doorColour, "What the photo did not show stays unknown")
            assertEquals(stored, outcome.assessment)
            assertTrue(stored.observations.isEmpty(), "A look is not an observation")
        }

    @Test
    fun aColourTheOwnerPicksWhileThePhotoIsAnalysedIsNotUndoneByTheAnalysis() =
        runTest {
            // The photo is already there; the owner then asks for it to be looked at.
            val withPhoto = controller(agent = null).addPhoto(assessment, ElementType.FACADE, validPhoto).assessment
            val photoId = withPhoto.evidence.single().id
            // While the model works, the owner picks the colour of the walls and of the door on the model step.
            val picking = {
                stored =
                    stored.copy(
                        appearance =
                            BuildingAppearance(
                                wallColour = AppearanceColour.chosenByOwner(0x112233),
                                doorColour = AppearanceColour.chosenByOwner(0x445566),
                            ),
                    )
            }
            val controller =
                InspectionController(
                    agent = ColouringAgent(whileAnalysing = picking),
                    photoStore =
                        EvidencePhotoStore(
                            Path(SystemTemporaryDirectory, "structlens-look-${Random.nextLong().toString(16)}"),
                        ),
                    update = { _, change -> change(stored).also { stored = it } },
                    loadPhoto = { AgentPhoto(it.id, it.subject, "image/jpeg", byteArrayOf(1)) },
                )

            controller.analysePhoto(withPhoto, photoId, ownerAgreedToSend = true)

            val look = assertNotNull(stored.appearance)
            assertEquals(AppearanceColour.chosenByOwner(0x112233), look.wallColour, "The owner's wall colour stays")
            assertEquals(
                AppearanceColour.chosenByOwner(0x445566),
                look.doorColour,
                "And the door the model never named",
            )
            // What the owner did not pick still comes from the photo.
            assertEquals(AppearanceColour.seenInPhoto(0x783C1E, photoId), look.roofColour)
            assertEquals(WallFinish.PLASTERED, look.wallFinish?.finish)
        }
}
