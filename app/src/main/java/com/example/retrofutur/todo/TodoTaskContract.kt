package com.example.retrofutur.todo

// Contrat pour accès au ContentProvider de ToDoToday
object TodoTaskContract {
    const val AUTHORITY    = "com.example.todotoday.provider"
    const val TASKS_PATH   = "tasks"
    const val CONTENT_URI  = "content://$AUTHORITY/$TASKS_PATH"

    object Columns {
        const val ID           = "id"
        const val TITLE        = "title"
        const val IS_COMPLETED = "isCompleted"
        const val PRIORITY     = "priority"
        const val DEADLINE     = "deadline"
        const val CATEGORY_ID  = "categoryId"
        const val SORT_INDEX   = "sortIndex"
        const val CREATED_AT   = "createdAt"
    }

    const val ACTION_ADD_TASK    = "com.example.todotoday.ACTION_ADD_TASK"
    const val ACTION_TOGGLE_TASK = "com.example.todotoday.ACTION_TOGGLE_TASK"
    const val EXTRA_TASK_TITLE   = "task_title"
    const val EXTRA_TASK_ID      = "task_id"
}
