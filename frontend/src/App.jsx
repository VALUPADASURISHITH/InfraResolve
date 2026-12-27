import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { DashboardLayout } from './layouts/DashboardLayout.jsx';
import { FoundationOverviewPage } from './pages/FoundationOverviewPage.jsx';
import { UiDesignSystemPage } from './pages/UiDesignSystemPage.jsx';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<DashboardLayout />}>
          <Route path="/" element={<FoundationOverviewPage />} />
          <Route path="/design-system" element={<UiDesignSystemPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
