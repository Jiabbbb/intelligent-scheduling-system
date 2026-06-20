param(
    [ValidateSet(
        "all",
        "smoke",
        "auth",
        "user_role_permission",
        "rbac",
        "audit",
        "enterprise_store",
        "org",
        "store_operation",
        "store_ops",
        "system",
        "enterprise",
        "scheduling",
        "full",
        "entry",
        "login",
        "dashboard",
        "user_center",
        "user_management",
        "role_management",
        "menu_management",
        "login_log",
        "operation_log",
        "enterprise_management",
        "store_management",
        "position_management",
        "rule_management",
        "festival_management",
        "store_user_management",
        "message_management",
        "scheduling_result_page",
        "user_management_full",
        "role_management_full",
        "menu_management_full",
        "log_management_full",
        "enterprise_management_full",
        "store_management_full",
        "position_management_full",
        "rule_management_full",
        "festival_management_full",
        "store_user_management_full",
        "message_management_full",
        "scheduling_task_full",
        "scheduling_result_full",
        "query_task",
        "add_task",
        "result",
        "logout",
        "login_empty_username",
        "login_empty_password",
        "login_wrong_password",
        "login_wrong_verification_code",
        "unauthenticated_redirect",
        "admin_dashboard",
        "enterprise_dashboard",
        "store_dashboard",
        "store_forbidden_menu_management",
        "user_query_reset",
        "user_form_validation",
        "user_assign_role_dialog",
        "user_assign_store_dialog",
        "role_query_reset",
        "role_form_validation",
        "role_assign_auth_dialog",
        "menu_query_reset",
        "menu_form_validation",
        "menu_delete_cancel",
        "login_log_username_filter",
        "login_log_status_filter",
        "operation_log_module_filter",
        "operation_log_delete_cancel",
        "enterprise_query_reset",
        "enterprise_form_validation",
        "store_query_reset",
        "store_form_validation",
        "position_tree_query",
        "position_form_validation",
        "festival_query_reset",
        "festival_form_validation",
        "store_user_query_reset",
        "store_user_assign_role_dialog",
        "store_user_assign_store_dialog",
        "message_query_reset",
        "message_form_validation",
        "message_publish_cancel",
        "rule_position_dialog",
        "rule_form_validation",
        "task_invalid_date_validation",
        "task_workday_dialog",
        "task_import_dialog",
        "result_week_view_switch",
        "result_staff_post_view_switch",
        "result_calendar_view_switch",
        "ui_interaction_checkpoint",
        "business_logic_flow_checkpoint",
        "data_persistence_checkpoint",
        "api_integration_contract_checkpoint",
        "permission_security_checkpoint",
        "fault_tolerance_checkpoint"
    )]
    [string]$Case = "all"
)

$ErrorActionPreference = "Stop"
if (Get-Variable -Name PSNativeCommandUseErrorActionPreference -Scope Global -ErrorAction SilentlyContinue) {
    $Global:PSNativeCommandUseErrorActionPreference = $false
}
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$VenvPython = Join-Path $Root ".venv\Scripts\python.exe"
$Requirements = Join-Path $Root "requirements.txt"

if (-not (Test-Path $VenvPython)) {
    python -m venv (Join-Path $Root ".venv")
}

& $VenvPython -m pip install -r $Requirements

if (-not $env:ISS_REDIS_HOST) { $env:ISS_REDIS_HOST = "127.0.0.1" }
if (-not $env:ISS_REDIS_PORT) { $env:ISS_REDIS_PORT = "6379" }
if ($null -eq $env:ISS_REDIS_PASSWORD) { $env:ISS_REDIS_PASSWORD = "" }
$env:PYTHONUNBUFFERED = "1"

& $VenvPython -u (Join-Path $Root "selenium_uft_replacement.py") --case $Case
exit $LASTEXITCODE
