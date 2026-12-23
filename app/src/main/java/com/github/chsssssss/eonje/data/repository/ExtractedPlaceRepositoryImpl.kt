package com.github.chsssssss.eonje.data.repository

import com.github.chsssssss.eonje.data.local.ExtractedPlaceDao
import com.github.chsssssss.eonje.data.local.ExtractedPlaceEntity
import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.repository.ExtractedPlaceRepository
import javax.inject.Inject

class ExtractedPlaceRepositoryImpl @Inject constructor(
    private val dao: ExtractedPlaceDao,
) : ExtractedPlaceRepository {
    override suspend fun findForPost(postId: String): List<ExtractedPlace> =
        dao.findForPost(postId).map { ExtractedPlace(name = it.name, region = it.region) }

    override suspend fun replaceForPost(postId: String, places: List<ExtractedPlace>) =
        dao.replaceForPost(
            postId,
            places.mapIndexed { index, place -> ExtractedPlaceEntity(postId, index, place.name, place.region) },
        )
}
