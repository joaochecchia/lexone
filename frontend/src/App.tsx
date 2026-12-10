import { Toaster } from "@/components/ui/toaster";
import { Toaster as Sonner } from "@/components/ui/sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Routes, Route } from "react-router-dom";
import { AuthProvider } from "./contexts/AuthContext";
import { ChatProvider } from "@/contexts/ChatContext";
import { ProtectedRoute } from "./components/ProtectedRoute";

// Public Pages
import LandingPage from "./pages/LandingPage";
import Checkout from "./pages/Checkout";
import Login from "./pages/Login";

// Client Pages
import ClientChat from "./pages/client/Chat";
import ClientAssinatura from "./pages/client/Assinatura";

// Admin Pages
import AdminEscritorios from "./pages/admin/Escritorios";
import AdminDonos from "./pages/admin/Donos";
import AdminAdmins from "./pages/admin/Admins";

// Dono Pages
import DonoChats from "./pages/dono/Chats";
import DonoChatView from "./pages/dono/ChatView";
import DonoAdvogados from "./pages/dono/Advogados";
import DonoClientes from "./pages/dono/Clientes";

// Advogado Pages
import AdvogadoChats from "./pages/advogado/Chats";
import AdvogadoChatView from "./pages/advogado/ChatView";

import Perfil from "./pages/Perfil";
import VerificarEmail from "./pages/VerificarEmail";
import NotFound from "./pages/NotFound";

const queryClient = new QueryClient();

const App = () => (
  <QueryClientProvider client={queryClient}>
    <TooltipProvider>
      <Toaster />
      <Sonner />
      <BrowserRouter>
        <AuthProvider>
          <Routes>
            {/* ================= PUBLIC ================= */}
            <Route path="/" element={<LandingPage />} />
            <Route path="/checkout" element={<Checkout />} />
            <Route path="/login" element={<Login />} />
            <Route path="/verificar-email" element={<VerificarEmail />} />

            {/* ================= CLIENTE ================= */}
            <Route
              path="/cliente/*"
              element={
                <ProtectedRoute requiredRole="cliente">
                  <ChatProvider>
                    <Routes>
                      <Route path="chat" element={<ClientChat />} />
                      <Route path="assinatura" element={<ClientAssinatura />} />
                      <Route path="perfil" element={<Perfil />} />
                    </Routes>
                  </ChatProvider>
                </ProtectedRoute>
              }
            />

            {/* ================= ADMIN ================= */}
            <Route
              path="/admin/escritorios"
              element={<ProtectedRoute requiredRole="admin"><AdminEscritorios /></ProtectedRoute>}
            />
            <Route
              path="/admin/donos"
              element={<ProtectedRoute requiredRole="admin"><AdminDonos /></ProtectedRoute>}
            />
            <Route
              path="/admin/admins"
              element={<ProtectedRoute requiredRole="admin"><AdminAdmins /></ProtectedRoute>}
            />
            <Route
              path="/admin/perfil"
              element={<ProtectedRoute requiredRole="admin"><Perfil /></ProtectedRoute>}
            />

            {/* ================= DONO ================= */}
            <Route
              path="/dono/chats"
              element={<ProtectedRoute requiredRole="dono"><DonoChats /></ProtectedRoute>}
            />
            <Route
              path="/dono/chat-view"
              element={<ProtectedRoute requiredRole="dono"><DonoChatView /></ProtectedRoute>}
            />
            <Route
              path="/dono/advogados"
              element={<ProtectedRoute requiredRole="dono"><DonoAdvogados /></ProtectedRoute>}
            />
            <Route
              path="/dono/clientes"
              element={<ProtectedRoute requiredRole="dono"><DonoClientes /></ProtectedRoute>}
            />
            <Route
              path="/dono/perfil"
              element={<ProtectedRoute requiredRole="dono"><Perfil /></ProtectedRoute>}
            />

            {/* ================= ADVOGADO ================= */}
            <Route
              path="/advogado/chats"
              element={<ProtectedRoute requiredRole="advogado"><AdvogadoChats /></ProtectedRoute>}
            />
            <Route
              path="/advogado/chat-view"
              element={<ProtectedRoute requiredRole="advogado"><AdvogadoChatView /></ProtectedRoute>}
            />
            <Route
              path="/advogado/perfil"
              element={<ProtectedRoute requiredRole="advogado"><Perfil /></ProtectedRoute>}
            />

            {/* ================= 404 ================= */}
            <Route path="*" element={<NotFound />} />
          </Routes>
        </AuthProvider>
      </BrowserRouter>
    </TooltipProvider>
  </QueryClientProvider>
);

export default App;
