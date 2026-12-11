package com.lateralnord.sonetlauncher.data

/**
 * The main-list sections with [app] moved into the section below [dividerId] (null: the
 * first section), in alphabetical place. A section left empty disappears with its divider.
 */
fun List<MainSection>.withAppIn(app: AppEntry, dividerId: String?): List<MainSection> {
    if (none { it.dividerId == dividerId }) return this
    return map { section ->
        val others = section.apps.filterNot { it.key == app.key }
        val apps = if (section.dividerId == dividerId) (others + app).sortedWith(appOrder()) else others
        section.copy(apps = apps)
    }.filter { it.apps.isNotEmpty() }
}

/**
 * The main-list sections with [app] moved into a section of its own, with divider [newId],
 * just above the section with divider [beforeDividerId] (null: after the last section).
 * A section left empty disappears with its divider.
 */
fun List<MainSection>.withNewSection(app: AppEntry, beforeDividerId: String?, newId: String): List<MainSection> {
    val index = if (beforeDividerId == null) size else indexOfFirst { it.dividerId == beforeDividerId }
    if (index <= 0) return this
    return map { section -> section.copy(apps = section.apps.filterNot { it.key == app.key }) }
        .toMutableList()
        .apply { add(index, MainSection(newId, listOf(app))) }
        .filter { it.apps.isNotEmpty() }
}

/**
 * The main-list sections with [app] moved into a section of its own at the very top. The first
 * section is the one without a divider, so [app] takes that place, and the apps that were in
 * it move below a new divider, [newId]. A section left empty disappears with its divider.
 */
fun List<MainSection>.withNewFirstSection(app: AppEntry, newId: String): List<MainSection> {
    val rest = map { section -> section.copy(apps = section.apps.filterNot { it.key == app.key }) }
        .filter { it.apps.isNotEmpty() }
    if (rest.isEmpty()) return this
    val first = rest.first()
    val below = if (first.dividerId == null) listOf(first.copy(dividerId = newId)) + rest.drop(1) else rest
    return listOf(MainSection(null, listOf(app))) + below
}

/**
 * The layout with [key] in the same section as [other]. If no section claims [other], it's in
 * the default section, and so is [key] already.
 */
fun SectionLayout.withNextTo(key: String, other: String): SectionLayout = copy(
    top = if (other in top) top - key + key else top,
    dividers = dividers.map { if (other in it.members) it.copy(members = it.members - key + key) else it },
)
