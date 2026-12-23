package com.eid.wedjat.engine

/**
 * What to do with the server's answer to a resume request.
 *
 * A download that stopped keeps its bytes in a `.part` file and asks the server for
 * the rest with `Range: bytes=<offset>-`. The answer decides everything: a 206 adds
 * to what is on disk, a 200 means the server ignored the range and the file must be
 * rewritten from zero, and a 416 means the local copy is already as big as the
 * remote file, so continuing is impossible and starting over is the only way out.
 * (Before this, a 416 kept the part file and every retry failed the same way.)
 */
object ResumePlan {

    const val OK = 200
    const val PARTIAL = 206
    const val RANGE_NOT_SATISFIABLE = 416

    sealed interface Answer {
        /** 206: keep the local bytes and append from [offset]. */
        data class Partial(val offset: Long, val total: Long) : Answer

        /** 200: the whole file is coming; anything already on disk is stale. */
        data class Whole(val total: Long) : Answer

        /** 416: the local copy cannot be continued; ask for the whole file again. */
        data object Restart : Answer

        data class Failed(val code: Int) : Answer
    }

    fun answer(status: Int, requestedOffset: Long, contentLength: Long): Answer = when {
        status == PARTIAL -> Answer.Partial(
            offset = requestedOffset,
            total = if (contentLength >= 0) requestedOffset + contentLength else -1L,
        )

        status == OK -> Answer.Whole(contentLength)
        status == RANGE_NOT_SATISFIABLE -> Answer.Restart
        status in 200..299 -> Answer.Whole(contentLength)
        else -> Answer.Failed(status)
    }
}
