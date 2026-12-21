# Room, DataStore, Navigation 3 and kotlinx.serialization ship their own consumer rules.

# Glance stores the names of these classes to find the widgets on the home screen, so they must not change between versions.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
