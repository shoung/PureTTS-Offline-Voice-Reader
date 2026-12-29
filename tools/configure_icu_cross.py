from pathlib import Path
p=Path('native-build/neutts/runtime/cmake/icu/CMakeLists.txt')
s=p.read_text()
start=s.index('# icupkg, with ICU')
end=s.index('target_link_libraries(neutts_icu_i18n',start)
s=s[:start]+'''# Cross-build: use the official ICU 78.3 complete data archive directly.
set(NEUTTS_ICU_DATA ${src}/data/in/icudt78l.dat)
configure_file(data.c.in ${CMAKE_CURRENT_BINARY_DIR}/data.c @ONLY)
add_library(neutts_icu_data STATIC EXCLUDE_FROM_ALL ${CMAKE_CURRENT_BINARY_DIR}/data.c)
set_source_files_properties(${CMAKE_CURRENT_BINARY_DIR}/data.c PROPERTIES OBJECT_DEPENDS ${NEUTTS_ICU_DATA})
set_target_properties(neutts_icu_data PROPERTIES POSITION_INDEPENDENT_CODE ON)
''' + s[end:]
p.write_text(s)
