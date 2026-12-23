package vn.edu.course.chat.ui.inbox;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;

import org.junit.Test;

import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationPeerDto;

public class ConversationTitleTest {
    @Test
    public void directConversationUsesPeerDisplayName() {
        ConversationListItemDto conversation = new ConversationListItemDto();
        conversation.type = "DIRECT";
        conversation.peerUser = new ConversationPeerDto();
        conversation.peerUser.displayName = "  Alex  ";

        assertEquals(
                "Alex",
                ConversationTitle.getTitle(conversation, "Direct conversation", "Group")
        );
    }

    @Test
    public void readsPeerDisplayNameFromConversationResponse() {
        ConversationListItemDto conversation = new Gson().fromJson(
                "{\"type\":\"DIRECT\",\"peer_user\":{\"display_name\":\"Morgan\"}}",
                ConversationListItemDto.class
        );

        assertEquals(
                "Morgan",
                ConversationTitle.getTitle(conversation, "Direct conversation", "Group")
        );
    }

    @Test
    public void missingPeerNameUsesDirectFallback() {
        ConversationListItemDto conversation = new ConversationListItemDto();
        conversation.type = "DIRECT";

        assertEquals(
                "Direct conversation",
                ConversationTitle.getTitle(conversation, "Direct conversation", "Group")
        );
    }

    @Test
    public void groupConversationKeepsGroupTitle() {
        ConversationListItemDto conversation = new ConversationListItemDto();
        conversation.type = "GROUP";
        conversation.title = "Project";

        assertEquals(
                "Project",
                ConversationTitle.getTitle(conversation, "Direct conversation", "Group")
        );
    }

    @Test
    public void groupConversationDisplaysGroupPrefix() {
        ConversationListItemDto conversation = new ConversationListItemDto();
        conversation.type = "GROUP";
        conversation.title = "Project";

        assertEquals(
                "Group: Project",
                ConversationTitle.getDisplayTitle(
                        conversation,
                        "Direct conversation",
                        "Group conversation",
                        "Group: %1$s"
                )
        );
    }

    @Test
    public void initialsUseFirstAndLastWords() {
        assertEquals("NA", ConversationTitle.getInitials("Nguyen Van A"));
        assertEquals("AM", ConversationTitle.getInitials("Alex Morgan"));
        assertEquals("A", ConversationTitle.getInitials("Alex"));
    }

    @Test
    public void blankNameUsesPlaceholderInitial() {
        assertEquals("?", ConversationTitle.getInitials("  "));
    }
}
