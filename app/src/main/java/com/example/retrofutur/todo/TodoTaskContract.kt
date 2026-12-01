package com.example.retrofutur.todo

// Contrat pour accès au ContentProvider de ToDoToday
object TodoTaskContract {
    const val AUTHORITY    = "com.example.todotoday.provider"
    const val TASKS_PATH   = "tasks"
    const val CONTENT_URI  = "content://$AUTHORITY/$TASKS_PATH"

    /** Package of ToDoToday (launch intent, package visibility). */
    const val PACKAGE_NAME = "com.example.todotoday"

    /**
     * Optional query parameter on [CONTENT_URI]. Without it the provider returns the active
     * tasks visible today (default, unchanged). With `scope=deadlines` it returns the tasks
     * not completed whose deadline is overdue or within [DEADLINES_DAYS_AHEAD] days.
     */
    const val PARAM_SCOPE          = "scope"
    const val SCOPE_DEADLINES      = "deadlines"
    const val DEADLINES_DAYS_AHEAD = 7L
    const val DEADLINES_URI        = "$CONTENT_URI?$PARAM_SCOPE=$SCOPE_DEADLINES"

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
