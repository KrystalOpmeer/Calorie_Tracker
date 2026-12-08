# R8 rules for the release build.
# Room, Hilt, WorkManager, DataStore, Navigation and kotlinx.serialization ship their own
# consumer rules, so nothing app-specific is needed yet. Add rules here only for code reached
# by reflection that those libraries do not cover.

# Keep line numbers in crash reports while hiding the original source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
