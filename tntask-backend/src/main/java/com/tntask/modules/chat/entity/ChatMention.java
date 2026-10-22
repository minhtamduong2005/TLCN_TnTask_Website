package com.tntask.modules.chat.entity;

import com.tntask.modules.auth.entity.User;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * ChatMention entity — liên kết người dùng được @mention trong tin nhắn (SRS FR-CHAT-04).
 */
@Entity
@Table(name = "chat_mention")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMention {

    @EmbeddedId
    private ChatMentionId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("chatMessageId")
    @JoinColumn(name = "chat_message_id")
    private ChatMessage chatMessage;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;
}
