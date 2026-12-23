package com.krikbuzz.live.ai;

import com.krikbuzz.live.entity.CommentaryStatus;

/**
 * Result of AI commentary generation for a single ball sequence.
 */
public record CommentaryResult(
        long seq,
        String commentary,
        CommentaryStatus status
) {
}
