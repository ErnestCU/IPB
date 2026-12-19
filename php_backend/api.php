<?php
// api.php - API de Sincronización para Control IPB
require_once 'db.php';

// Permitir peticiones seguras desde la aplicación Android o Web
header("Access-Control-Allow-Origin: *");
header("Access-Control-Allow-Methods: GET, POST, OPTIONS");
header("Access-Control-Allow-Headers: Content-Type, Access-Control-Allow-Headers, Authorization, X-Requested-With");

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    exit(0);
}

$action = isset($_GET['action']) ? $_GET['action'] : '';

switch ($action) {
    case 'get_all':
        // Obtener todos los datos consolidados del servidor
        try {
            $products = $pdo->query("SELECT * FROM products")->fetchAll();
            $sales = $pdo->query("SELECT * FROM sales")->fetchAll();
            $purchases = $pdo->query("SELECT * FROM currency_purchases")->fetchAll();
            $logs = $pdo->query("SELECT * FROM inventory_logs")->fetchAll();
            
            // Convertir tipos de datos para que coincidan exactamente con la app Kotlin
            foreach ($products as &$p) {
                $p['id'] = (int)$p['id'];
                $p['price'] = (float)$p['price'];
                $p['stock'] = (int)$p['stock'];
            }
            foreach ($sales as &$s) {
                $s['id'] = (int)$s['id'];
                $s['productId'] = (int)$s['productId'];
                $s['priceAtSale'] = (float)$s['priceAtSale'];
                $s['quantity'] = (int)$s['quantity'];
                $s['timestamp'] = (float)$s['timestamp'];
                $s['isPaid'] = (bool)$s['isPaid'];
                $s['profitAtSale'] = (float)$s['profitAtSale'];
            }
            foreach ($purchases as &$cp) {
                $cp['id'] = (int)$cp['id'];
                $cp['usdAmount'] = (float)$cp['usdAmount'];
                $cp['rate'] = (float)$cp['rate'];
                $cp['timestamp'] = (float)$cp['timestamp'];
            }
            foreach ($logs as &$l) {
                $l['id'] = (int)$l['id'];
                $l['productId'] = (int)$l['productId'];
                $l['changeAmount'] = (int)$l['changeAmount'];
                $l['timestamp'] = (float)$l['timestamp'];
                $l['isManual'] = (bool)$l['isManual'];
            }

            echo json_encode([
                "status" => "success",
                "products" => $products,
                "sales" => $sales,
                "currency_purchases" => $purchases,
                "inventory_logs" => $logs
            ]);
        } catch (Exception $e) {
            echo json_encode([
                "status" => "error",
                "message" => "Error al obtener datos consolidados: " . $e->getMessage()
            ]);
        }
        break;

    case 'sync_all':
        // Recibe los datos locales en formato JSON y realiza una fusión bidireccional (upsert)
        if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
            echo json_encode(["status" => "error", "message" => "Método HTTP no permitido"]);
            exit;
        }

        $input = json_decode(file_get_contents('php://input'), true);
        if (!$input) {
            echo json_encode(["status" => "error", "message" => "Formato de datos JSON inválido o vacío"]);
            exit;
        }

        try {
            $pdo->beginTransaction();

            // 1. Sincronizar catálogo de Productos (Insertar o Actualizar)
            if (isset($input['products']) && is_array($input['products'])) {
                $stmt = $pdo->prepare("INSERT INTO products (id, name, price, stock) 
                    VALUES (:id, :name, :price, :stock) 
                    ON DUPLICATE KEY UPDATE name = :name2, price = :price2, stock = :stock2");
                
                foreach ($input['products'] as $product) {
                    $stmt->execute([
                        ':id' => $product['id'],
                        ':name' => $product['name'],
                        ':price' => $product['price'],
                        ':stock' => $product['stock'],
                        ':name2' => $product['name'],
                        ':price2' => $product['price'],
                        ':stock2' => $product['stock']
                    ]);
                }
            }

            // 2. Sincronizar Registro de Ventas (Insertar o Actualizar)
            if (isset($input['sales']) && is_array($input['sales'])) {
                $stmt = $pdo->prepare("INSERT INTO sales (id, productId, productName, priceAtSale, quantity, paymentMethod, timestamp, isPaid, debtorName, profitAtSale) 
                    VALUES (:id, :productId, :productName, :priceAtSale, :quantity, :paymentMethod, :timestamp, :isPaid, :debtorName, :profitAtSale) 
                    ON DUPLICATE KEY UPDATE productId = :productId2, productName = :productName2, priceAtSale = :priceAtSale2, quantity = :quantity2, paymentMethod = :paymentMethod2, timestamp = :timestamp2, isPaid = :isPaid2, debtorName = :debtorName2, profitAtSale = :profitAtSale2");
                
                foreach ($input['sales'] as $sale) {
                    $stmt->execute([
                        ':id' => $sale['id'],
                        ':productId' => $sale['productId'],
                        ':productName' => $sale['productName'],
                        ':priceAtSale' => $sale['priceAtSale'],
                        ':quantity' => $sale['quantity'],
                        ':paymentMethod' => $sale['paymentMethod'],
                        ':timestamp' => $sale['timestamp'],
                        ':isPaid' => $sale['isPaid'] ? 1 : 0,
                        ':debtorName' => $sale['debtorName'],
                        ':profitAtSale' => isset($sale['profitAtSale']) ? (double)$sale['profitAtSale'] : 0.0,
                        ':productId2' => $sale['productId'],
                        ':productName2' => $sale['productName'],
                        ':priceAtSale2' => $sale['priceAtSale'],
                        ':quantity2' => $sale['quantity'],
                        ':paymentMethod2' => $sale['paymentMethod'],
                        ':timestamp2' => $sale['timestamp'],
                        ':isPaid2' => $sale['isPaid'] ? 1 : 0,
                        ':debtorName2' => $sale['debtorName'],
                        ':profitAtSale2' => isset($sale['profitAtSale']) ? (double)$sale['profitAtSale'] : 0.0
                    ]);
                }
            }

            // 3. Sincronizar Compras de Dólares (Divisas)
            if (isset($input['currency_purchases']) && is_array($input['currency_purchases'])) {
                $stmt = $pdo->prepare("INSERT INTO currency_purchases (id, usdAmount, rate, timestamp) 
                    VALUES (:id, :usdAmount, :rate, :timestamp) 
                    ON DUPLICATE KEY UPDATE usdAmount = :usdAmount2, rate = :rate2, timestamp = :timestamp2");
                
                foreach ($input['currency_purchases'] as $purchase) {
                    $stmt->execute([
                        ':id' => $purchase['id'],
                        ':usdAmount' => $purchase['usdAmount'],
                        ':rate' => $purchase['rate'],
                        ':timestamp' => $purchase['timestamp'],
                        ':usdAmount2' => $purchase['usdAmount'],
                        ':rate2' => $purchase['rate'],
                        ':timestamp2' => $purchase['timestamp']
                    ]);
                }
            }

            // 4. Sincronizar Historial de Inventario (Logs)
            if (isset($input['inventory_logs']) && is_array($input['inventory_logs'])) {
                $stmt = $pdo->prepare("INSERT INTO inventory_logs (id, productId, productName, changeAmount, type, timestamp, monthYear, isManual) 
                    VALUES (:id, :productId, :productName, :changeAmount, :type, :timestamp, :monthYear, :isManual) 
                    ON DUPLICATE KEY UPDATE productId = :productId2, productName = :productName2, changeAmount = :changeAmount2, type = :type2, timestamp = :timestamp2, monthYear = :monthYear2, isManual = :isManual2");
                
                foreach ($input['inventory_logs'] as $log) {
                    $stmt->execute([
                        ':id' => $log['id'],
                        ':productId' => $log['productId'],
                        ':productName' => $log['productName'],
                        ':changeAmount' => $log['changeAmount'],
                        ':type' => $log['type'],
                        ':timestamp' => $log['timestamp'],
                        ':monthYear' => $log['monthYear'],
                        ':isManual' => $log['isManual'] ? 1 : 0,
                        ':productId2' => $log['productId'],
                        ':productName2' => $log['productName'],
                        ':changeAmount2' => $log['changeAmount'],
                        ':type2' => $log['type'],
                        ':timestamp2' => $log['timestamp'],
                        ':monthYear2' => $log['monthYear'],
                        ':isManual2' => $log['isManual'] ? 1 : 0
                    ]);
                }
            }

            $pdo->commit();

            // Devolver todos los datos sincronizados y unificados de vuelta a la aplicación cliente
            $products = $pdo->query("SELECT * FROM products")->fetchAll();
            $sales = $pdo->query("SELECT * FROM sales")->fetchAll();
            $purchases = $pdo->query("SELECT * FROM currency_purchases")->fetchAll();
            $logs = $pdo->query("SELECT * FROM inventory_logs")->fetchAll();

            // Formatear tipos de datos finales
            foreach ($products as &$p) {
                $p['id'] = (int)$p['id'];
                $p['price'] = (float)$p['price'];
                $p['stock'] = (int)$p['stock'];
            }
            foreach ($sales as &$s) {
                $s['id'] = (int)$s['id'];
                $s['productId'] = (int)$s['productId'];
                $s['priceAtSale'] = (float)$s['priceAtSale'];
                $s['quantity'] = (int)$s['quantity'];
                $s['timestamp'] = (float)$s['timestamp'];
                $s['isPaid'] = (bool)$s['isPaid'];
                $s['profitAtSale'] = (float)$s['profitAtSale'];
            }
            foreach ($purchases as &$cp) {
                $cp['id'] = (int)$cp['id'];
                $cp['usdAmount'] = (float)$cp['usdAmount'];
                $cp['rate'] = (float)$cp['rate'];
                $cp['timestamp'] = (float)$cp['timestamp'];
            }
            foreach ($logs as &$l) {
                $l['id'] = (int)$l['id'];
                $l['productId'] = (int)$l['productId'];
                $l['changeAmount'] = (int)$l['changeAmount'];
                $l['timestamp'] = (float)$l['timestamp'];
                $l['isManual'] = (bool)$l['isManual'];
            }

            echo json_encode([
                "status" => "success",
                "message" => "Sincronización bidireccional exitosa",
                "products" => $products,
                "sales" => $sales,
                "currency_purchases" => $purchases,
                "inventory_logs" => $logs
            ]);

        } catch (Exception $e) {
            if ($pdo->inTransaction()) {
                $pdo->rollBack();
            }
            echo json_encode([
                "status" => "error",
                "message" => "Error crítico durante la transacción de sincronización: " . $e->getMessage()
            ]);
        }
        break;

    default:
        echo json_encode([
            "status" => "error",
            "message" => "Acción API no permitida."
        ]);
        break;
}
?>
