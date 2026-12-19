<?php
// db.php - Configuración de la base de datos en Awardspace
header('Content-Type: application/json; charset=utf-8');

// Configuración de conexión de Awardspace
// NOTA: Reemplaza estos datos con los que te proporcione Awardspace en la sección "Database Manager"
$host = "fdb1030.awardspace.net"; // Reemplaza con tu Host de Awardspace (ej. fdbXX.awardspace.net)
$dbname = "tu_base_de_datos";     // Reemplaza con el nombre de tu base de datos
$username = "tu_usuario";         // Reemplaza con tu usuario de base de datos o de Awardspace
$password = "tu_contraseña";      // Reemplaza con tu contraseña de base de datos

try {
    $pdo = new PDO("mysql:host=$host;dbname=$dbname;charset=utf8mb4", $username, $password, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
} catch (PDOException $e) {
    echo json_encode([
        "status" => "error",
        "message" => "Error de conexión con la base de datos: " . $e->getMessage()
    ]);
    exit;
}
?>
