if(NOT TARGET cxx::cxx)
add_library(cxx::cxx STATIC IMPORTED)
set_target_properties(cxx::cxx PROPERTIES
    IMPORTED_LOCATION "/home/sandbox/.gradle/caches/8.14/transforms/309c000c987a20b4945e1d0c2007df1b/transformed/libcxx-27.0.12077973/prefab/modules/cxx/libs/android.armeabi-v7a/libcxx.a"
    INTERFACE_INCLUDE_DIRECTORIES "/home/sandbox/.gradle/caches/8.14/transforms/309c000c987a20b4945e1d0c2007df1b/transformed/libcxx-27.0.12077973/prefab/modules/cxx/include"
    INTERFACE_LINK_LIBRARIES ""
)
endif()

